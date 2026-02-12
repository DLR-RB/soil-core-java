package soil.subscriptions;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import soil.components.Receiver;
import soil.components.Subscription;
import soil.primitives.Path;
import soil.primitives.Sample;

/**
 * A class to manage a single storage subscription.
 */
public final class StorageSubscription implements Subscription {

    /** The receiver of updates that match the subscription */
    private final Receiver receiver;

    /** Callback to cancel the subscription */
    private Runnable cancelCallback;

    /** Root of the subscription tree */
    private final SubscriptionTree root = new SubscriptionTree();

    public StorageSubscription(Receiver receiver, Runnable cancelCallback) {
        this.receiver = receiver;
        this.cancelCallback = cancelCallback;
    }

    // ------------------- Receiver Notification -------------------

    public void receive(List<Sample> samples, Path path) {
        receiver.receive(samples, path);
    }

    // ------------------- Subscription -------------------

    public boolean isSubscribed(Path path) {
        return root.isSubscribed(path);
    }

    @Override
    public CompletableFuture<Void> include(Path path, Long depth) {
        root.include(path, depth);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> exclude(Path path, Long depth) {
        root.exclude(path, depth);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> deleteRules(Path path, Long depth) {
        root.deleteRulesAt(path, depth);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> cancel() {
        if (cancelCallback != null) {
            cancelCallback.run();
            cancelCallback = null;
        }
        return CompletableFuture.completedFuture(null);
    }
}
