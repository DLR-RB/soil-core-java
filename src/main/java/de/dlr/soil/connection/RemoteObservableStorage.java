package de.dlr.soil.connection;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.ObservableStorage;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;

/**
 * Connect to a remote component that provides storage and observation.
 * <br>
 * Internally manages a RemoteObservable and a RemoteStorage and distributes messages to both.
 */
public final class RemoteObservableStorage implements MessageReceiver, ObservableStorage {

    private final RemoteObservable observable;
    private final RemoteStorage storage;

    /**
     * Create a connection to an observable storage over a connection.
     * @param connection The connection where the component is hosted
     */
    public RemoteObservableStorage(MessageConnection connection) {
        this(connection, true);
    }

    /**
     * Create a connection to an observable storage over a connection.
     * @param connection The connection where the component is hosted
     * @param requestTimeout The number of seconds to wait until timeout of requests
     */
    public RemoteObservableStorage(MessageConnection connection, Duration requestTimeout) {
        this(connection, true, requestTimeout);
    }

    /**
     * Create a connection to an observable storage over a connection.
     * @param connection The connection where the component is hosted
     * @param limitReceptionToSubscription Only forward received subscription data to the receiver, ignore other data
     */
    public RemoteObservableStorage(MessageConnection connection, boolean limitReceptionToSubscription) {
        this(connection, limitReceptionToSubscription, Duration.ofSeconds(30));
    }

    /**
     * Create a connection to an observable storage over a connection.
     * @param connection The connection where the component is hosted
     * @param limitReceptionToSubscription Only forward received subscription data to the receiver, ignore other data
     * @param requestTimeout The number of seconds to wait until timeout of requests
     */
    public RemoteObservableStorage(MessageConnection connection, boolean limitReceptionToSubscription, Duration requestTimeout) {
        this.observable = new RemoteObservable(connection, limitReceptionToSubscription);
        this.storage = new RemoteStorage(connection, requestTimeout);

        // Register this object as the receiver of messages
        connection.setReceiver(this).join();
    }

    /**
     * Access the underlying connection.
     * @return The stored message connection where the observable is connected
     */
    public MessageConnection getConnection() {
        return storage.getConnection();
    }

    // MARK: MessageReceiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        return CompletableFuture.runAsync(() -> {
            switch (message.type()) {
                case DATA -> {
                    Long id = message.id();
                    if (id != null) {
                        // Messages with an id are responses, which are not subscription data.
                        // The storage drops the responses that don't belong to an outstanding request
                        storage.accept(message);
                    } else {
                        storage.accept(message);
                        observable.accept(message);
                    }
                }
                case REQUEST, DELETION_REQUEST ->
                    storage.accept(message);
                case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_DELETION, SUBSCRIPTION_EXCLUSION ->
                    observable.accept(message);
            }
        });
    }

    // MARK: Observable

    /**
     * Set the receiver for data matching the subscription.
     *
     * @param receiver the receiver of data matching the subscription
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        return observable.setReceiver(receiver);
    }

    /**
     * Get the receiver for matching data from the remote.
     * @return The receiver, if set
     */
    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return observable.getReceiver();
    }

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path,@Nullable Long depth) {
        return observable.subscribe(path, depth);
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, @Nullable Long depth) {
        return observable.unsubscribe(path, depth);
    }

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> deleteRules(@NotNull Path path, @Nullable Long depth) {
        return observable.deleteRules(path, depth);
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        return observable.isSubscribed(path);
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        return observable.reduce(tree, path);
    }

    // MARK: Storage

    /**
     * Receive a tree of samples.
     *
     * @param tree The tree to store
     * @param path The root path of the tree
     * @return A request handle to wait until the tree is stored
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return storage.accept(tree, path);
    }

    /**
     * Receive samples for a path.
     * <br>
     * The default implementation creates a SampleTree and calls `accept(SampleTree, Path)`.
     *
     * @param samples the samples to store
     * @param path the path associated with the samples
     * @return a future that can be awaited for completion of the reception
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return storage.accept(samples, path);
    }

    /**
     * Retrieve a tree for a given path and interval.
     *
     * @param path The requested path
     * @param start The start of the interval (exclusive)
     * @param end The end of the interval (inclusive)
     * @param depth The number of levels to include below the path
     * @param limitPerNode The maximum number of samples for each node in the tree
     * @return The requested tree
     */
    @Override
    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    /**
     * Delete data from storage.
     * @param path The path of the node targeted for the delete.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full sub-tree.
     * @return A future that can be awaited for completion.
     */
    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, Instant start, Instant end, Long depth, @Nullable Long limitPerNode) {
        return storage.delete(path, start, end, depth, limitPerNode);
    }
}
