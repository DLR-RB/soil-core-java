package de.dlr.soil.subscriptions;

import java.time.Instant;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.ObservableStorage;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;

/**
 * A class to manage a single storage subscription.
 */
public final class StorageSubscription implements ObservableStorage {

    /** The storage where the subscription is made */
    private final @NotNull Storage storage;

    /** The receiver of updates that match the subscription */
    private volatile @Nullable Receiver receiver;

    /** Root of the subscription tree */
    private final SubscriptionTree root = new SubscriptionTree();

    private final int id;

    /**
     * Create an empty subscription
     * @param storage The storage where the subscription is made
     * @param receiver The receiver of matching data
     */
    public StorageSubscription(@NotNull Storage storage, @Nullable Receiver receiver) {
        this.receiver = receiver;
        this.id = new Random().nextInt();
        this.storage = storage;
    }

    /**
     * Create an empty subscription
     * @param storage The storage where the subscription is made
     */
    public StorageSubscription(@NotNull Storage storage) {
        this(storage, null);
    }

    /**
     * The unique id of the subscription
     * @return The id assigned on creation
     */
    public int getId() {
        return id;
    }

    /**
     * Set the receiver for data matching the subscription.
     *
     * @param receiver the receiver of data matching the subscription
     */
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        this.receiver = receiver;
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Get the receiver for matching data.
     * @return The receiver, if set
     */
    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return CompletableFuture.completedFuture(receiver);
    }

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path, Long depth) {
        synchronized (root) {
            root.include(path, depth);
            return CompletableFuture.completedFuture(null);
        }
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, Long depth) {
        synchronized (root) {
            root.exclude(path, depth);
            return CompletableFuture.completedFuture(null);
        }
    }

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> deleteRules(@NotNull Path path, Long depth) {
        synchronized (root) {
            root.deleteRulesAt(path, depth);
            return CompletableFuture.completedFuture(null);
        }
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        synchronized (root) {
            return root.isSubscribed(path);
        }
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        synchronized (root) {
            return root.reduce(tree, path);
        }
    }

    // MARK: Storage

    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return storage.delete(path, start, end, depth, limitPerNode);
    }

    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return storage.accept(tree, path);
    }
}
