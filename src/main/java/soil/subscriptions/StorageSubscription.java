package soil.subscriptions;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Observable;
import soil.components.Receiver;
import soil.data.Path;
import soil.data.SampleTree;

/**
 * A class to manage a single storage subscription.
 */
public final class StorageSubscription implements Observable {

    /** The receiver of updates that match the subscription */
    private @Nullable Receiver receiver;

    /** Root of the subscription tree */
    private final SubscriptionTree root = new SubscriptionTree();

    /**
     * Create an empty subscription
     * @param receiver The receiver of matching data
     */
    public StorageSubscription(@Nullable Receiver receiver) {
        this.receiver = receiver;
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
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path, Long depth) {
        root.include(path, depth);
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, Long depth) {
        root.exclude(path, depth);
        return CompletableFuture.completedFuture(null);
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
        root.deleteRulesAt(path, depth);
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        return root.isSubscribed(path);
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        return root.reduce(tree, path);
    }
}
