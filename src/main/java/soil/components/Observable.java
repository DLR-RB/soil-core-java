package soil.components;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.primitives.SubTree;

/**
 * A component that tracks and responds to subscription requests.
 *
 * The name "Observable" indicates that changes to the component's data
 * can be monitored using subscription rules.
 *
 * Rejected terms:
 * - Broker: implies negotiating data transfer
 * - Dispatcher: implies scheduling
 * - Notifier: suggests limited client agency; "notification" implies only events
 * - Publisher: not clear that observers request which data to receive
 */
public interface Observable {

    /**
     * Set the receiver for data matching the subscription.
     *
     * @param receiver the receiver of data matching the subscription
     */
    void setReceiver(@Nullable Receiver receiver);

    /**
     * Get the receiver for matching data.
     * @return The receiver, if set
     */
    @Nullable Receiver getReceiver();

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @NotNull CompletableFuture<Void> subscribe(@NotNull Path path, @Nullable Long depth);

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, @Nullable Long depth);

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    @NotNull CompletableFuture<Void> deleteRules(@NotNull Path path, @Nullable Long depth);

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    boolean isSubscribed(Path path);

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path);

    /**
     * Forward the tree and path if it matches the subscription rules.
     * @param tree The tree to distribute
     * @param path The path of the tree
     */
    default @NotNull CompletableFuture<Void> distribute(SampleTree tree, Path path) {
        // Get the receiver of the subscription data
        Receiver receiver = getReceiver();
        if (receiver == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Filter the data according to the subscription rules
        SampleTree reduced = reduce(tree, path);
        if (reduced == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Select only the smallest tree,
        // in case the subscription rules removed some parts
        // that left only a single path at the root
        SubTree sub = reduced.containedTree();
        Path finalPath = path.appending(sub.path());

        return receiver.accept(sub.tree(), finalPath);
    }

    // MARK: Default implementations for optional arguments

    /**
     * Subscribe to the full tree.
     *
     * @return a request handle that can be used to wait until inclusion is complete
     */
    default @NotNull CompletableFuture<Void> subscribe() {
        return subscribe(Path.empty(), null);
    }

    /**
     * Subscribe to the full tree at a path.
     *
     * @param path the path to include
     * @return a request handle that can be used to wait until inclusion is complete
     */
    default @NotNull CompletableFuture<Void> subscribe(@NotNull Path path) {
        return subscribe(path, null);
    }

    /**
     * Subscribe to the full tree up to a given depth.
     *
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    default @NotNull CompletableFuture<Void> subscribe(@Nullable Long depth) {
        return subscribe(Path.empty(), depth);
    }

    /**
     * Exclude the full tree from the subscriptions.
     *
     * Note that inclusion rules below the root node will remain active and take priority.
     * Use `deleteRules()` to remove subcription rules.
     *
     * @return a request handle that can be used to wait until exclusion is complete
     */
    default @NotNull CompletableFuture<Void> unsubscribe() {
        return unsubscribe(Path.empty(), null);
    }

    /**
     * Exclude the tree at a path from the subscription.
     *
     * @param path the path to exclude
     * @return a request handle that can be used to wait until exclusion is complete
     */
    default @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path) {
        return unsubscribe(path, null);
    }

    /**
     * Exclude a number of levels below the root from the subscription.
     *
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    default @NotNull CompletableFuture<Void> unsubscribe(@Nullable Long depth) {
        return unsubscribe(Path.empty(), depth);
    }

    /**
     * Delete all subscription rules.
     *
     * @return a request handle that can be used to wait until the deletion is complete
     */
    default @NotNull CompletableFuture<Void> deleteRules() {
        return deleteRules(Path.empty(), null);
    }

    /**
     * Delete all subscription rules at and below a path.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    default @NotNull CompletableFuture<Void> deleteRules(@NotNull Path path) {
        return deleteRules(path, null);
    }

    /**
     * Delete all subscription rules at the root with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    default @NotNull CompletableFuture<Void> deleteRules(@Nullable Long depth) {
        return deleteRules(Path.empty(), depth);
    }

}
