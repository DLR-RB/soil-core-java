package de.dlr.soil.connection;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Distributor;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.messaging.MessageType;

/**
 * Encapsulate a remote component that provides storage to treat it like local storage.
 */
public class RemoteStorage implements MessageReceiver, Storage, Distributor {

    private final MessageConnection connection;
    private final RemoteDataRequests requests;
    private final Duration requestTimeout;

    /** The ID counter for requests, incremented for each new request. */
    private final AtomicInteger lastRequestId = new AtomicInteger(0);

    /**
     * Treat a remote as storage
     * @param connection The connection to the remote
     * @param requestTimeout The time to wait until requests time out
     */
    public RemoteStorage(MessageConnection connection, Duration requestTimeout) {
        this.connection = connection;
        this.requests = new RemoteDataRequests();
        this.requestTimeout = requestTimeout;

        // Register to receive messages from the remote component
        connection.setReceiver(this).join();
    }

    /**
     * Treat a remote as storage, with a default timeout of 30 seconds
     * @param connection The connection to the remote
     */
    public RemoteStorage(MessageConnection connection) {
        this(connection, Duration.ofSeconds(30));
    }

    /**
     * Release the resources held internally.
     * Call this function before releasing the object.
     */
    public void shutdown() {
        requests.shutdown();
    }

    /**
     * Set the receiver for data received by the remote that was not requested
     *
     * @param receiver The receiver of the data coming in over this connection
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        return requests.setReceiver(receiver);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return requests.getReceiver();
    }

    /**
     * Access the underlying connection.
     * @return The stored message connection where the observable is connected
     */
    public MessageConnection getConnection() {
        return connection;
    }

    /**
     * Check if a request with the given id is waiting for responses
     * @param id The id of the request
     * @return true, if responses for the request are expected
     */
    public boolean hasPendingRequest(long id) {
        return requests.hasRequest(id);
    }

    private long nextRequestId() {
        return lastRequestId.incrementAndGet();
    }

    private void send(Message message) {
        connection.send(message);
    }

    /**
     * Schedule the timeout of a request, without occupying a thread while waiting.
     * @param id The id of the request
     * @param timeout The future to cancel to remove the scheduled timeout
     */
    private void startRequestTimeout(long id, CompletableFuture<Void> timeout) {
        // The timeout is handled on the common pool, so that callbacks of the request
        // don't delay other timeouts
        timeout.orTimeout(requestTimeout.toMillis(), TimeUnit.MILLISECONDS)
                .whenCompleteAsync((unused, error) -> {
                    if (error instanceof TimeoutException) {
                        reachedTimeout(id);
                    }
                });
    }

    private void reachedTimeout(long id) {
        requests.cancel(id);
    }

    // MARK: MessageReceiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        if (message.type() == MessageType.DATA) {
            requests.didReceive(message);
        }
        // Other message types (request, deletionRequest, subscription...) are ignored
        return CompletableFuture.completedFuture(null);
    }

    // MARK: Storage

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return connection.accept(samples, path);
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return connection.accept(tree, path);
    }

    @Override
    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        long id = nextRequestId();

        CompletableFuture<Void> timeout = new CompletableFuture<>();
        CompletableFuture<SampleTree> future = new CompletableFuture<>();
        DataRequest request = new DataRequest(path, start, end, depth, limitPerNode, future, timeout);
        requests.add(id, request);
        // Started after the request is added, so that the timeout always finds it
        startRequestTimeout(id, timeout);

        // Send request message to remote
        send(Message.request(path, start, end, limitPerNode, depth, id));
        return future;
    }

    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        Message message = Message.delete(path, start, end, limitPerNode, depth);
        return connection.send(message);
    }
}
