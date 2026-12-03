package de.dlr.soil.storage;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.subscriptions.StorageSubscription;
import de.dlr.soil.utils.Actor;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A storage wrapper that allows multiple subscribers.
 * <br>
 * MultiSubscriberStorage extends Actor, so the life cycle of each object must be properly managed.
 * Call shutdown() or close() before releasing each object, to release the actor resources and prevent resource leakage.
 */
public class MultiSubscriberStorage extends Actor implements Storage {

    private final Storage storage;

    private final Map<Integer, StorageSubscription> subscriptions;

    /**
     * Wrap a storage to make it observable by multiple subscribers
     * @param storage The storage to observe.
     */
    public MultiSubscriberStorage(Storage storage) {
        this.storage = storage;
        subscriptions = new ConcurrentHashMap<>();
    }

    /**
     * Create a new subscription with a receiver
     * @param receiver The receiver of the subscription data
     * @return The subscription to manage the rules
     */
    public StorageSubscription createSubscription(@Nullable Receiver receiver) {
        StorageSubscription subscription = new StorageSubscription(this, receiver);
        subscriptions.put(subscription.getId(), subscription);
        return subscription;
    }

    /**
     * Create a new subscription without a receiver
     * @return The new subscription to manage the rules
     */
    public StorageSubscription createSubscription() {
        return createSubscription(null);
    }

    /**
     * Remove a subscription
     * @param subscriptionId The id of the subscription to remove.
     */
    public void removeSubscription(int subscriptionId) {
        subscriptions.remove(subscriptionId);
    }

    /**
     * Remove a subscription
     * @param subscription The subscription to remove
     */
    public void removeSubscription(StorageSubscription subscription) {
        removeSubscription(subscription.getId());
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
        return storage.accept(tree, path).thenCompose(unused -> this.run(() -> distribute(tree, path)));
    }

    private void distribute(@NotNull SampleTree tree, @NotNull Path path) {
        for (StorageSubscription subscription : subscriptions.values()) {
            subscription.distribute(tree, path);
        }
    }
}
