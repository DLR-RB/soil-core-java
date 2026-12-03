package de.dlr.soil.storage;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.ObservableStorage;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.subscriptions.StorageSubscription;

/**
 * A wrapper to make a storage observable
 */
public final class ObservingStorage implements ObservableStorage {

    private final Storage storage;

    /** The subscription rules for this storage */
    private final StorageSubscription subscription;

    private final boolean limitReceptionToSubscription;

    /**
     * Observe a storage
     * @param storage The storage to observe
     */
    public ObservingStorage(Storage storage) {
        this(storage, true);
    }

    /**
     * Observe a storage
     * @param storage The storage to observe
     * @param limitReceptionToSubscription Indicate if only subscribed data should be received
     */
    public ObservingStorage(Storage storage, boolean limitReceptionToSubscription) {
        this.storage = storage;
        subscription = new StorageSubscription(this);
        this.limitReceptionToSubscription = limitReceptionToSubscription;
    }

    // MARK: Observable

    /**
     * Set the receiver for data matching the subscription.
     *
     * @param receiver the receiver of data matching the subscription
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        return subscription.setReceiver(receiver);
    }

    /**
     * Get the receiver for matching data.
     * @return The receiver, if set
     */
    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return subscription.getReceiver();
    }

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path, @Nullable Long depth) {
        return subscription.subscribe(path, depth);
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, @Nullable Long depth) {
        return subscription.unsubscribe(path, depth);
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
        return subscription.deleteRules(path, depth);
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        return subscription.isSubscribed(path);
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        return subscription.reduce(tree, path);
    }

    // MARK: Storage

    /**
     * Forward data to the storage, and then notify subscribers.
     * @param tree The tree to store and distribute
     * @param path The path of the tree
     * @return A future to wait for the storage of the data.
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        // First store the new data, then distribute it to the subscriptions
        return storage.accept(tree, path).thenCompose(v -> forwardToReceiver(tree, path));
    }

    private CompletableFuture<Void> forwardToReceiver(@NotNull SampleTree tree, @NotNull Path path) {
        return subscription.getReceiver().thenCompose(receiver -> {
            if (receiver == null) {
                return CompletableFuture.completedFuture(null);
            }

            if (limitReceptionToSubscription) {
                return distribute(tree, path);
            } else {
                return receiver.accept(tree, path);
            }
        });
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
     * @param path The path of the node targeted for deletion.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full subtree.
     * @return A future that can be awaited for completion.
     */
    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, Instant start, Instant end, Long depth, @Nullable Long limitPerNode) {
        return storage.delete(path, start, end, depth, limitPerNode);
    }
}
