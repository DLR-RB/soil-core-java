package soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Receiver;
import soil.components.Storage;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Exposes a Storage over a MessageConnection transport.
 *
 * Incoming request messages are processed and answered.
 * Incoming data messages are inserted into the storage.
 * Deletion requests are executed.
 *
 * This class also implements the storage interface locally, forwarding all actions to the underlying storage.
 */
public class HostedStorage implements MessageReceiver, Storage {

    /** The hosted storage implementation */
    private final @NotNull Storage storage;

    /** The transport connection */
    private final @NotNull MessageConnection connection;

    // ---------------------------------------------------------------------
    // Constructor
    // ---------------------------------------------------------------------

    /**
     * Create a hosted storage.
     *
     * @param storage    The storage to expose
     * @param connection The transport connection
     */
    public HostedStorage(
        @NotNull Storage storage,
        @NotNull MessageConnection connection
    ) {
        this.storage = storage;
        this.connection = connection;

        // Register as message receiver (async)
        connection.setReceiver(this);
    }

    /**
     * Access the connection to directly send data.
     * @return The stored message connection over which the storage is hosted
     */
    public Receiver getConnection() {
        return connection;
    }

    // ---------------------------------------------------------------------
    // Sending
    // ---------------------------------------------------------------------

    /**
     * Send a message over the connection.
     */
    private @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        return connection.send(message);
    }

    // ---------------------------------------------------------------------
    // MessageReceiver
    // ---------------------------------------------------------------------

    /**
     * Central message dispatch entry point.
     */
    @Override
    public @NotNull CompletableFuture<Void> didReceive(@NotNull Message message) {
        return CompletableFuture.runAsync(() -> {
            switch (message.type()) {
                case DATA -> handleData(message);
                case REQUEST -> handleRequest(message);
                case DELETION_REQUEST -> handleDeletion(message);
                case SUBSCRIPTION_INCLUSION,
                     SUBSCRIPTION_EXCLUSION,
                     SUBSCRIPTION_DELETION -> {
                    // Ignored by hosted storage
                }
            }
        });
    }

    // ---------------------------------------------------------------------
    // Data handling
    // ---------------------------------------------------------------------

    private void handleData(@NotNull Message message) {
        // Collect all samples (from the value field and samples field)
        List<Sample> samples = message.allSamples();
        Path path = message.path();
        Long id = message.id();

        if (samples.isEmpty()) {
            // Even if the message contains no samples, we still send an acknowledgement
            if (id != null) {
                send(Message.acknowledge(id, path));
            }
            return;
        }

        CompletableFuture<Void> request = storage.receive(samples, path);

        // Check if the message contains an id,
        // which means that an acknowledgement is expected
        if (id == null) {
            return;
        }

        // Wait for the + acknowledge
        CompletableFuture.runAsync(() -> {
            try {
                request.get();
                send(Message.acknowledge(id, path));
            } catch (Exception e) {
                // TODO: Handle exception
                System.out.println("HostedStorage: Wrapped storage failed to receive samples (path " + message.path() + "): " + e);
                // We don't acknowledge the message on error
            }
        });
    }

    // ---------------------------------------------------------------------
    // Request handling
    // ---------------------------------------------------------------------

    private void handleRequest(@NotNull Message message) {
        Path path = message.path();
        storage.tree(path, message.time(), message.end(), message.depth(), message.count())
            .thenAccept(tree -> {
                Long id = message.id();
                if (id == null) {
                    // If no request id is given, then we just send the tree without counting the samples
                    sendTree(tree, path, null, null);
                    return;
                }

                long count = tree.numberOfNodesWithSamples();

                if (count == 0) {
                    // If no samples are available, send an empty message to complete the request
                    send(Message.samples(List.of(), path, id, 1l));
                    return;
                }
                // Send the tree with the completed count
                sendTree(tree, path, id, count);
            });
    }

    // ---------------------------------------------------------------------
    // Tree sending
    // ---------------------------------------------------------------------

    private void sendTree(@NotNull SampleTree tree, @NotNull Path path, @Nullable Long request, @Nullable Long count) {
        if (!tree.samples().isEmpty()) {
            Message message = Message.samples(tree.samples(), path, request, count);
            send(message);
        }

        for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
            Path childPath = path.appending(entry.getKey());

            sendTree(entry.getValue(), childPath, request, count);
        }
    }

    // ---------------------------------------------------------------------
    // Deletion handling
    // ---------------------------------------------------------------------

    private void handleDeletion(@NotNull Message message) {
        Path path = message.path();

        CompletableFuture<Void> request = storage.delete(path, message.time(), message.end(), message.depth());

        Long id = message.id();
        if (id == null) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                request.get();
            } catch (Exception e) {
                // TODO: Handle error
                System.out.println("HostedStorage: Wrapped storage failed to delete at path " + path);
            }
            send(Message.acknowledge(id, path));
        });
    }

    // ---------------------------------------------------------------------
    // Storage forwarding
    // ---------------------------------------------------------------------

    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull List<Sample> samples, @NotNull Path path) {
        return storage.receive(samples, path);
    }

    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return storage.receive(tree, path);
    }

    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(
        @NotNull Path path,
        @Nullable Instant start,
        @Nullable Instant end,
        @Nullable Long depth,
        @Nullable Long limitPerNode
    ) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public @NotNull CompletableFuture<Void> delete(
        @NotNull Path path,
        @Nullable Instant start,
        @Nullable Instant end,
        @Nullable Long depth
    ) {
        return storage.delete(
            path,
            start,
            end,
            depth
        );
    }
}
