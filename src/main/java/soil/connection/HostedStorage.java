package soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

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
 * This class emulates Swift actor semantics using a
 * single-thread executor to guarantee serialized access.
 */
public class HostedStorage implements MessageReceiver, Storage {

    /** The hosted storage implementation */
    private final Storage storage;

    /** The transport connection */
    private final MessageConnection connection;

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
        Storage storage,
        MessageConnection connection
    ) {
        this.storage = storage;
        this.connection = connection;

        // Register as message receiver (async)
        connection.setReceiver(this);
    }

    // ---------------------------------------------------------------------
    // Sending
    // ---------------------------------------------------------------------

    /**
     * Send a message over the connection.
     */
    private CompletableFuture<Void> send(Message message) {
        return connection.send(message);
    }

    // ---------------------------------------------------------------------
    // MessageReceiver
    // ---------------------------------------------------------------------

    /**
     * Central message dispatch entry point.
     */
    @Override
    public CompletableFuture<Void> didReceive(Message message) {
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

    private void handleData(Message message) {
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

    private void handleRequest(Message message) {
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

    private void sendTree(SampleTree tree, Path path, Long request, Long count) {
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

    private void handleDeletion(Message message) {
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
    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        return storage.receive(samples, path);
    }

    @Override
    public CompletableFuture<Void> receive(SampleTree tree, Path path) {
        return storage.receive(tree, path);
    }

    @Override
    public CompletableFuture<SampleTree> tree(
        Path path,
        Instant start,
        Instant end,
        Long depth,
        Long limitPerNode
    ) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public CompletableFuture<Void> delete(
        Path path,
        Instant start,
        Instant end,
        Long depth
    ) {
        return storage.delete(
            path,
            start,
            end,
            depth
        );
    }
}
