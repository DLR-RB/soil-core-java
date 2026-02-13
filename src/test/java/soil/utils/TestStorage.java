package soil.utils;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Storage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.storage.InMemoryStorage;

public class TestStorage implements Storage {

    private InMemoryStorage wrapped;

    private AtomicBoolean didWrite = new AtomicBoolean(false);
    private AtomicBoolean didRead = new AtomicBoolean(false);
    private AtomicBoolean didDelete = new AtomicBoolean(false);

    public TestStorage() {
        wrapped = new InMemoryStorage();
    }

    /**
     * Retrieve a tree for a given path and interval.
     * May take time; uses virtual threads or async internally.
     *
     * @param path the requested path
     * @param start the start of the interval (exclusive)
     * @param end the end of the interval (inclusive)
     * @param depth the number of levels to include below the path
     * @param limitPerNode max samples per node
     * @return a SampleTree
     */
    public CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return wrapped.tree(path, start, end, depth, limitPerNode).thenApply(result -> {
            didRead.set(true);
            return result;
        });
    }

    /**
     * Receive samples for a path.
     * Should return immediately; completion can be awaited on the returned future.
     *
     * @param samples the samples to store
     * @param path the path associated with the samples
     * @return a Request that can be awaited for completion
     */
    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        return wrapped.receive(samples, path).thenRun(() -> {
            didWrite.set(true);
        });
    }

    /**
     * Delete data from storage.
     * Returns a future that can be awaited for completion.
     */
    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        return wrapped.delete(path, start, end, depth).thenRun(() -> {
            didDelete.set(true);
        });
    }

    public boolean didRead() {
        return didRead.get();
    }

    public boolean didWrite() {
        return didWrite.get();
    }

    public boolean didDelete() {
        return didDelete.get();
    }

    public boolean waitForRead() {
        return waitFor(didRead);
    }

    public boolean waitForWrite() {
        return waitFor(didWrite);
    }

    public boolean waitForDelete() {
        return waitFor(didDelete);
    }

    public void resetWaiting() {
        didRead.set(false);
        didWrite.set(false);
        didDelete.set(false);
    }

    private boolean waitFor(AtomicBoolean value) {
        int tries = 10;
        while (tries > 0) {
            if (value.get()) {
                return true;
            }
            try {
                Thread.sleep(50);
            } catch (Exception e) {
                return false;
            }
            tries -= 1;
        }
        return false;
    }
}
