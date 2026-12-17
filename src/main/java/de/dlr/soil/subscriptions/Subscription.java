package de.dlr.soil.subscriptions;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Observable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;

/**
 * A class to manage a single storage subscription.
 */
public final class Subscription implements Observable {

    /** The manager coordinating the subscriptions */
    private final @NotNull SubscriptionManager manager;

    /** The receiver of updates that match the subscription */
    private volatile @Nullable Receiver receiver;

    /** The identifier of the subscription (random number) */
    private final int id;

    /**
     * Create an empty subscription.
     * Subscriptions should only be created via SubscriptionProxy.create()
     * @param manager The manager coordinating the subscriptions
     * @param receiver The receiver of matching data
     */
    Subscription(@NotNull SubscriptionManager manager, @Nullable Receiver receiver) {
        this.receiver = receiver;
        this.id = new Random().nextInt();
        this.manager = manager;
    }

    /**
     * The unique id of the subscription
     * @return The id assigned on creation
     */
    public int getId() {
        return id;
    }

    // MARK: Distributor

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

    // MARK: Observable

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path, Long depth) {
        return manager.subscribe(id, path, depth);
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
        return manager.unsubscribe(id, path, depth);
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
        return manager.deleteRules(id, path, depth);
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        return manager.isSubscribed(id, path);
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        return manager.reduce(id, tree, path);
    }
}
