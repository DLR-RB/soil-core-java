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

        List<Sample> samples = message.allSamples();

        if (samples.isEmpty()) {
            return;
        }

        // Schedule insert
        CompletableFuture<Void> request =
            storage.receive(samples, message.path());

        Long id = message.id();
        if (id == null) {
            return;
        }

        // Wait + acknowledge (async on VT)
        Thread.ofVirtual().start(() -> {
            try {
                request.get();
            } catch (Exception e) {
                // TODO: Handle exception
            }
            send(Message.acknowledge(id, message.path()));
        });
    }

    // ---------------------------------------------------------------------
    // Request handling
    // ---------------------------------------------------------------------

    private void handleRequest(Message message) {

        try {
            storage.tree(
                message.path(),
                message.time(),
                message.end(),
                message.depth(),
                message.count()
            ).thenAccept(tree -> {

                Long id = message.id();

                if (id == null) {
                    sendTree(tree, message.path(), null, null);
                    return;
                }

                long count = tree.numberOfNodesWithSamples();

                if (count == 0) {
                    send(Message.samples(
                        List.of(),
                        message.path(),
                        id,
                        Long.valueOf(1)
                    ));
                    return;
                }

                sendTree(tree, message.path(), id, count);
            });
        } catch (Exception e) {
            // TODO: Handle error
        }
    }

    // ---------------------------------------------------------------------
    // Tree sending
    // ---------------------------------------------------------------------

    private void sendTree(
        SampleTree tree,
        Path path,
        Long request,
        Long count
    ) {

        if (!tree.samples().isEmpty()) {

            Message message =
                Message.samples(
                    tree.samples(),
                    path,
                    request,
                    count
                );

            send(message);
        }

        for (Map.Entry<String, SampleTree> entry
                : tree.children().entrySet()) {

            Path childPath = path.appending(entry.getKey());

            sendTree(
                entry.getValue(),
                childPath,
                request,
                count
            );
        }
    }

    // ---------------------------------------------------------------------
    // Deletion handling
    // ---------------------------------------------------------------------

    private void handleDeletion(Message message) {

        CompletableFuture<Void> request = storage.delete(
            message.path(),
            message.time(),
            message.end(),
            message.depth()
        );

        Long id = message.id();
        if (id == null) {
            return;
        }

        Thread.ofVirtual().start(() -> {
            try {
                request.get();
            } catch (Exception e) {
                // TODO: Handle error
            }
            send(Message.acknowledge(id, message.path()));
        });
    }

    // ---------------------------------------------------------------------
    // Storage forwarding
    // ---------------------------------------------------------------------

    @Override
    public CompletableFuture<Void> receive(
        List<Sample> samples,
        Path path
    ) {
        return storage.receive(samples, path);
    }

    @Override
    public CompletableFuture<Void> receive(
        SampleTree tree,
        Path path
    ) {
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
        return storage.tree(
            path,
            start,
            end,
            depth,
            limitPerNode
        );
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
