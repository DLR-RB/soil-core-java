package soil.connection;

import java.util.concurrent.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Receiver;
import soil.components.Storage;
import soil.data.Path;
import soil.data.SampleTree;
import soil.log.Logger;
import soil.messaging.Message;
import soil.messaging.MessageConnection;
import soil.messaging.MessageReceiver;

/**
 * Exposes a Storage over a MessageConnection transport.
 * <br>
 * Incoming request messages are processed and answered.
 * Incoming data messages are inserted into the storage.
 * Deletion requests are executed.
 * <br>
 * This class also implements the storage interface locally, forwarding all actions to the underlying storage.
 */
public class HostedStorage implements MessageReceiver, Receiver {

    /** The hosted storage implementation */
    private final @NotNull Storage storage;

    /** The transport connection */
    private final @NotNull MessageConnection connection;

    private @Nullable Logger log;

    /**
     * Create a hosted storage.
     *
     * @param storage    The storage to expose
     * @param connection The transport connection
     * @param logger The logger to use for occuring errors
     */
    public HostedStorage(
        @NotNull Storage storage,
        @NotNull MessageConnection connection,
        @Nullable Logger logger
    ) {
        this.storage = storage;
        this.connection = connection;
        this.log = logger;
        connection.setReceiver(this).join();
    }

    /**
     * Create a hosted storage without a logger.
     *
     * @param storage    The storage to expose
     * @param connection The transport connection
     */
    public HostedStorage(@NotNull Storage storage, @NotNull MessageConnection connection) {
        this(storage, connection, null);
    }

    /**
     * Set the logger of the component
     * @param logger The new logger to use
     */
    public void setLogger(@Nullable Logger logger) {
        this.log = logger;
    }

    /**
     * Get the logger currently used by the component
     * @return The current logger
     */
    public @Nullable Logger logger() {
        return this.log;
    }

    /**
     * Access the wrapped storage.
     * @return The storage exposed over the connection
     */
    public @NotNull Storage getStorage() {
        return storage;
    }

    // MARK: Connection

    /**
     * Access the underlying connection.
     * @return The stored message connection over which the observable storage is hosted
     */
    public @NotNull MessageConnection getConnection() {
        return connection;
    }

    /**
     * Send a message over the connection.
     */
    private @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        return connection.send(message);
    }

    // MARK: MessageReceiver

    /**
     * Central message dispatch entry point.
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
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

    // MARK: Data reception

    private void handleData(@NotNull Message message) {
        // Collect all samples (from the value field and samples field)
        SampleTree tree = message.tree();
        Path path = message.path();
        Long id = message.id();

        // Data without samples is never acknowledged. This includes acknowledgements,
        // which would otherwise be answered endlessly between two components
        boolean hasSamples = message.hasSamples();

        CompletableFuture<Void> request = storage.accept(tree, path);

        // Check if the message contains an id,
        // which means that an acknowledgement is expected
        if (id == null || !hasSamples) {
            return;
        }

        // Wait for the data to be stored, then acknowledge
        CompletableFuture.runAsync(() -> {
            try {
                request.get();
                send(Message.acknowledge(id, path));
            } catch (Exception e) {
                if (log != null) {
                    log.error("Failed to receive tree (path " + message.path() + "): " + e);
                }
                // We don't acknowledge the message on error
            }
        });
    }

    // MARK: Data Requests

    private void handleRequest(@NotNull Message message) {
        Path path = message.path();
        Long id = message.id();
        storage.tree(path, message.time(), message.end(), message.depth(), message.count())
            .whenComplete((tree, error) -> {
                if (error != null) {
                    if (log != null) {
                        log.error("Failed to get tree (path " + path + "): " + error);
                    }
                    if (id != null) {
                        // Requests with an id must receive at least one response
                        sendTree(SampleTree.empty(), path, id, 1L);
                    }
                    return;
                }
                if (id == null) {
                    // If no request id is given, then we just send the tree without counting the samples
                    sendTree(tree, path, null, null);
                    return;
                }

                // Send the tree with the completed count
                sendTree(tree, path, id, 1L);
            });
    }

    private void sendTree(@NotNull SampleTree tree, @NotNull Path path, @Nullable Long request, @Nullable Long count) {
        send(Message.tree(tree, path, request, count));
    }

    // MARK: Deletion

    private void handleDeletion(@NotNull Message message) {
        Path path = message.path();

        CompletableFuture<Void> request = storage.delete(path, message.time(), message.end(), message.depth(), message.count());

        Long id = message.id();
        if (id == null) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                request.get();
                send(Message.acknowledge(id, path));
            } catch (Exception e) {
                if (log != null) {
                    log.error("Wrapped storage failed to delete at path " + path + ": " + e);
                }
                // Like for data, failed operations are not acknowledged
            }
        });
    }

    // MARK: Receiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return storage.accept(tree, path);
    }
}
