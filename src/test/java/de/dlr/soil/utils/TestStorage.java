package de.dlr.soil.utils;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.storage.InMemoryStorage;

public class TestStorage implements Storage {

    private final InMemoryStorage wrapped;

    private final AtomicBoolean didWrite = new AtomicBoolean(false);
    private final AtomicBoolean didRead = new AtomicBoolean(false);
    private final AtomicBoolean didDelete = new AtomicBoolean(false);

    public TestStorage() {
        wrapped = new InMemoryStorage();
    }

    public void shutdown() {
        wrapped.shutdown();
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
    @Override
    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return wrapped.tree(path, start, end, depth, limitPerNode).thenApply(result -> {
            didRead.set(true);
            return result;
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return wrapped.accept(tree, path).thenRun(() -> {
            didWrite.set(true);
        });
    }

    /**
     * Delete data from storage.
     * Returns a future that can be awaited for completion.
     */
    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        return wrapped.delete(path, start, end, depth, limitPerNode).thenRun(() -> {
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
        // Wait generously, since the machine may be busy. The wait ends as soon as the condition is reached
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (value.get()) {
                return true;
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return value.get();
    }
}
