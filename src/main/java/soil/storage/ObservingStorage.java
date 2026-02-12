package soil.storage;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import soil.components.ObservableStorage;
import soil.components.Receiver;
import soil.components.Storage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.subscriptions.StorageSubscription;

/**
 * A wrapper to make a storage observable
 */
public final class ObservingStorage implements ObservableStorage {

    private final Storage storage;

    /** Subscriptions indexed by their id */
    private final Map<Long, StorageSubscription> subscriptions = new ConcurrentHashMap<>();

    private final AtomicLong lastId = new AtomicLong(0);

    public ObservingStorage(Storage storage) {
        this.storage = storage;
    }

    private long nextId() {
        return lastId.incrementAndGet();
    }

    private void cancelSubscription(long id) {
        subscriptions.remove(id);
    }

    // ================= Observable =================

    @Override
    public StorageSubscription subscribe(Receiver receiver) {
        long id = nextId();
        StorageSubscription subscription = new StorageSubscription(receiver, () -> {
            cancelSubscription(id);
        });
        subscriptions.put(id, subscription);
        return subscription;
    }

    // ================= Storage =================

    @Override
    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        if (samples.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        return storage.receive(samples, path).thenRun(() -> {
            // Notify subscriptions asynchronously (fire-and-forget)
            for (StorageSubscription subscription : subscriptions.values()) {
                if (subscription.isSubscribed(path)) {
                    subscription.receive(samples, path);
                }
            }
        });
    }

    @Override
    public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        return storage.delete(path, start, end, depth);
    }

    // Optional: get number of active subscriptions
    public int numberOfSubscriptions() {
        return subscriptions.size();
    }
}
