package de.dlr.soil.connection;

import java.util.concurrent.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.log.Logger;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;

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
        this(storage, connection, logger, true);
    }

    /**
     * Create a hosted storage, optionally without becoming the receiver of the connection.
     * <br>
     * A component that dispatches messages to several hosted components must be the only receiver
     * that is ever set, since messages received before are delivered to the first receiver.
     */
    HostedStorage(
        @NotNull Storage storage,
        @NotNull MessageConnection connection,
        @Nullable Logger logger,
        boolean registerAsReceiver
    ) {
        this.storage = storage;
        this.connection = connection;
        this.log = logger;
        if (registerAsReceiver) {
            connection.setReceiver(this).join();
        }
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
        // Data messages are not answered, see "No acknowledgements" in Messages.md
        storage.accept(message.tree(), message.path()).whenComplete((unused, error) -> {
            if (error != null && log != null) {
                log.error("Failed to receive tree (path " + message.path() + "): " + error);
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
                    // Every request is answered, so respond with an empty message if no data is available
                    sendTree(SampleTree.empty(), path, id);
                    return;
                }
                sendTree(tree, path, id);
            });
    }

    private void sendTree(@NotNull SampleTree tree, @NotNull Path path, @Nullable Long request) {
        // The response consists of a single message. This includes an empty response if no data is available
        send(Message.tree(tree, path, request, 1L));
    }

    // MARK: Deletion

    private void handleDeletion(@NotNull Message message) {
        // Deletions are not answered, see "No acknowledgements" in Messages.md
        storage.delete(message.path(), message.time(), message.end(), message.depth(), message.count())
            .whenComplete((unused, error) -> {
                if (error != null && log != null) {
                    log.error("Wrapped storage failed to delete at path " + message.path() + ": " + error);
                }
            });
    }

    // MARK: Receiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return storage.accept(tree, path);
    }
}
