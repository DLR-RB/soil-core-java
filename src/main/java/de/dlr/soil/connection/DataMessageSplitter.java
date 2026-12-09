package de.dlr.soil.connection;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.log.Logger;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.messaging.MessageType;
import de.dlr.soil.utils.Actor;

/**
 * A sequence of messages to transmit that belong to the same response.
 */
final class MessageSequence {

    /// The id of the original message
    private final Long request;

    /// The first message added to the sequence, used if the sequence contains no samples
    private Message first;

    /// The list of messages to send for this response
    private final List<MessageEntry> messages = new ArrayList<>();

    // The number of messages received for transmission
    private long received = 0;

    // The total number of messages expected for this response
    private long total = 0;

    /**
     * Create a sequence that collects the messages of a response until all are received.
     */
    MessageSequence(Long request) {
        this.request = request;
    }

    /**
     * Update the expected message count from a message of the response.
     */
    private void update(Long count) {
        if (count != null && count > total) {
            total = count;
        }
    }

    private void didReceiveMessage() {
        received++;

        // Ensure that the sequence is marked as complete,
        // if more messages are received than expected
        if (received > total) {
            total = received;
        }
    }

    /**
     * Add the contents of a message of the response.
     */
    void add(Message message) {
        if (first == null) {
            first = message;
        }
        update(message.count());
        add(message.tree(), message.path(), true);
        didReceiveMessage();
    }

    /**
     * Add a sample for a path to the message list.
     */
    private void add(Path path, @Nullable Value value, @Nullable Instant time) {
        messages.add(new MessageEntry(path, value, time));
    }

    /**
     * Add all samples of a tree to the message list.
     */
    private void add(SampleTree tree, Path path, boolean isRoot) {
        for (Sample sample : tree.samples()) {
            add(path, sample.value(), sample.timestamp());
        }

        // The nodes of a response that have no samples (e.g. for a count of 0) are only represented by their path.
        // The root of a message is not added, since an empty message is handled separately.
        if (request != null && !isRoot && tree.samples().isEmpty() && tree.children.isEmpty()) {
            add(path, null, null);
        }

        for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
            add(entry.getValue(), path.appending(entry.getKey()), false);
        }
    }

    /// The messages to transmit for the response
    boolean isComplete() {
        return received == total;
    }

    /**
     * Compute the total count and the id (of the request) to use for the outgoing messages.
     */
    CountAndId countAndId() {
        long size = messages.size();
        if (request != null) {
            return new CountAndId(size, request);
        }

        // Only responses have an id. The messages of other data are independent of each other,
        // so they are sent without an id. The count is only kept for responses without an id.
        if (first != null && first.count() != null) {
            return new CountAndId(size, null);
        }
        return new CountAndId(null, null);
    }

    /**
     * The message to send, if the sequence doesn't contain any samples,
     * e.g. for empty responses.
     */
    Message emptyMessage() {
        Long count = first.count() == null ? null : 1L;
        return new Message(MessageType.DATA, first.path(), SampleTree.empty(), first.time(), count, null, null, request);
    }

    Long getRequest() {
        return request;
    }

    List<MessageEntry> getMessages() {
        return messages;
    }

    /** A sample at a path, or a node without samples if the value is `null` */
    record MessageEntry(Path path, @Nullable Value value, @Nullable Instant time) { }

    record CountAndId(Long count, Long id) { }
}

/**
 * A converter that wraps a connection that sends complex messages and converts them to simple value messages.
 * <br>
 * Messages over arbitrary connections may contain multiple samples or additional child data.
 * The splitter splits these complex messages into multiple smaller messages only containing a single value,
 * to support message encodings that can't handle these fields.
 * <br>
 * For responses that are split into multiple messages, it waits until all are received,
 * and then sets the total count with the same request id for all simple messages.
 * Data that is not a response is split into independent messages without an id.
 */
public class DataMessageSplitter extends Actor implements MessageConnection, MessageReceiver {

    /// The wrapped connection for which to split the outgoing messages
    private final MessageConnection connection;

    /// The original receiver of the incoming messages
    private MessageReceiver receiver;

    /// The logger for internal errors
    private Logger log;

    /// The cached outgoing responses,
    /// so that the total number of messages can be calculated
    private final Map<Long, MessageSequence> outgoingMessages = new HashMap<>();

    /// An internal flag to only once create a log message if no receiver is present
    private boolean shouldWarnAboutMissingReceiver = true;

    /// The maximum number of messages to keep while no receiver is set
    private static final int MAX_PENDING_MESSAGES = 1024;

    /// Messages received before a receiver was set (e.g. while a server attaches its layers to a new connection),
    /// kept until a receiver is set. Only accessed on the actor.
    private final List<Message> pendingMessages = new ArrayList<>();

    /**
     * Wrap a connection to only transmit simple data messages.
     *
     * @param connection The connection for which to split outgoing messages
     */
    public DataMessageSplitter(MessageConnection connection) {
        this.connection = connection;
        connection.setReceiver(this);
    }

    // MARK: Sending

    /**
     * Transmit a message split into several simple messages if needed.
     */
    private void sendData(Message message) {
        // Create a sequence to store the message,
        // until all other messages of the same request are present.
        // Waiting is needed to calculate the new total number of messages,
        // which will be different from the `count` previously in the messages
        MessageSequence sequence = createOrGet(message.id());
        sequence.add(message);

        if (!sequence.isComplete()) {
            // Wait for remaining messages
            // TODO: Add timeout to send/discard incomplete sequence
            return;
        }

        sendSequence(sequence).join();
        remove(sequence);
    }

    /**
     * Send the messages of a response after all parts of the original response have been received.
     */
    private CompletableFuture<Void> sendSequence(MessageSequence sequence) {
        if (sequence.getMessages().isEmpty()) {
            // Empty responses must still be sent
            return connection.send(sequence.emptyMessage());
        }

        MessageSequence.CountAndId info = sequence.countAndId();

        CompletableFuture<Void> result = CompletableFuture.completedFuture(null);

        for (MessageSequence.MessageEntry message : sequence.getMessages()) {
            Message out = message.value() == null
                    ? Message.tree(SampleTree.empty(), message.path(), info.id(), info.count())
                    : Message.value(
                    message.value(),
                    message.path(),
                    message.time(),
                    info.id(),
                    info.count()
            );

            result = result.thenCompose(v -> connection.send(out));
        }
        return result;
    }

    /**
     * Create a message sequence for transmission.
     * <br>
     * If no request id is provided, then the sequence is not stored.
     */
    private MessageSequence createOrGet(Long request) {
        if (request == null) {

            // No request id provided, so the sequence will be handled
            // completely without storing it
            return new MessageSequence(null);
        }

        MessageSequence existing = outgoingMessages.get(request);
        if (existing != null) {
            return existing;
        }

        MessageSequence sequence = new MessageSequence(request);
        outgoingMessages.put(request, sequence);
        return sequence;
    }

    /**
     * Remove a tracked response from the cache after completion.
     */
    private void remove(MessageSequence sequence) {
        Long request = sequence.getRequest();
        if (request != null) {
            outgoingMessages.remove(request);
        }
    }

    /**
     * Remove all incomplete responses due to connection closure.
     */
    private void removeAll() {
        outgoingMessages.clear();
    }

    // MARK: MessageConnection

    /**
     * Send a message to the wrapped connection.
     *
     * @param message The message to send
     * @return A request to await completion of the request, which may not include transmission.
     * <br>
     * Note: The message may not be immediately forwarded if it is part of a response with several messages.
     * If the message consists of a complex tree, then it is separated into multiple
     * value messages.
     */
    @Override
    public @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        // Intercept data messages, forward the rest
        if (message.type() != MessageType.DATA) {
            return connection.send(message);
        }
        return run(() -> sendData(message));
    }

    // MARK: MessageDistributor

    /**
     * Set the receiver for messages coming in over this connection.
     *
     * @param receiver The receiver of incoming messages.
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable MessageReceiver receiver) {
        return run(() -> {
            this.receiver = receiver;
            if (receiver != null && !pendingMessages.isEmpty()) {
                // Deliver the messages received before the receiver was set, in order of reception
                List<Message> messages = new ArrayList<>(pendingMessages);
                pendingMessages.clear();
                for (Message message : messages) {
                    receiver.accept(message).exceptionally(error -> {
                        if (log != null) {
                            log.error("Failed to process received message: " + error);
                        }
                        return null;
                    });
                }
            }
        });
    }

    public @NotNull CompletableFuture<@Nullable MessageReceiver> getReceiver() {
        return run(() -> this.receiver);
    }

    // MARK: Connection

    /// Indicate if the connection is open and can receive and transmit data
    @Override
    public boolean isOpen() {
        return connection.isOpen();
    }

    /**
     * Close the connection.
     */
    @Override
    public void close() {
        connection.close();
    }

    /**
     * Execute a closure when the connection is closed.
     *
     * @param block The closure to execute.
     */
    @Override
    public void onClose(@Nullable Runnable block) {
        if (block == null) {
            connection.onClose(null);
            return;
        }
        connection.onClose(() -> {
            removeAll();
            block.run();
        });
    }

    // MARK: MessageReceiver

    /**
     * Process a message received over the connection.
     * <br>
     * Note: This method is called automatically by the connection,
     * and should not be called manually.
     *
     * @param message The received message.
     * @return A request to wait for completion
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        // Handle on the actor, so that the order relative to setReceiver() is preserved.
        // The actor doesn't wait for the receiver, so it can send messages while processing.
        return run(() -> forward(message)).thenCompose(future -> future);
    }

    private CompletableFuture<Void> forward(Message message) {
        MessageReceiver localReceiver = receiver;
        if (localReceiver == null) {
            // Keep the message until a receiver is set, it may be sent while the connection is set up
            if (pendingMessages.size() < MAX_PENDING_MESSAGES) {
                pendingMessages.add(message);
            } else if (shouldWarnAboutMissingReceiver) {
                if (log != null) {
                    log.warn("No receiver for message, discarding");
                }
                shouldWarnAboutMissingReceiver = false;
            }
            return CompletableFuture.completedFuture(null);
        }

        shouldWarnAboutMissingReceiver = true; // Reset flag
        return localReceiver.accept(message);
    }
}
