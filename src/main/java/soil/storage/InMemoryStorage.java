package soil.storage;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Storage;
import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.utils.Actor;

/**
 * A simple in-memory storage that keeps all values in memory.
 * <br>
 * InMemoryStorage extends Actor, so the life cycle of each object must be properly managed.
 * Call shutdown() before releasing each object, to release the actor resources and prevent resource leakage.
 */
public class InMemoryStorage extends Actor implements Storage {

    private final SampleTree root;

    /**
     * Create an empty database that stores data in memory.
     */
    public InMemoryStorage() {
        this(new SampleTree());
    }

    /**
     * Create a database with existing data.
     * The tree must be sorted to work properly.
     * @param root The data at the root
     */
    public InMemoryStorage(SampleTree root) {
        this.root = root;
    }

    // MARK: Receiver

    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return run(() -> {
            root.getOrCreateTree(path).insertIntoSortedSamples(samples);
        });
    }

    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return run(() -> {
            root.getOrCreateTree(path).insertIntoSortedTree(tree);
        });
    }

    // MARK: Provider

    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            SampleTree node = root.existingTree(path);
            if (node == null) {
                return SampleTree.empty();
            }
            return node.tree(start, end, depth, limitPerNode);
        });
    }

    // MARK: Storage

    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            SampleTree node = root.existingTree(path);
            if (node == null) {
                return;
            }
            node.delete(start, end, depth, limitPerNode);
        });
    }
}
