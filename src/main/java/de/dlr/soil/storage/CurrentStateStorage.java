package de.dlr.soil.storage;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Tree;
import de.dlr.soil.utils.Actor;

/**
 * A storage implementation that only keeps the most recent value
 */
public class CurrentStateStorage extends Actor implements Storage {

    private final Tree<Sample> root;

    /**
     * Create an empty storage that saves only the most recent value
     */
    public CurrentStateStorage() {
        this(new Tree<>());
    }

    /**
     * Create a storage with existing data
     * @param root The data at the root
     */
    public CurrentStateStorage(Tree<Sample> root) {
        this.root = root;
    }

    /**
     * All data stored in the storage
     * @return The data at the root
     */
    public Tree<Sample> getData() {
        return root;
    }

    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return run(() -> {
            save(root.getOrCreateTree(path), samples);
        });
    }

    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return run(() -> {
            save(root.getOrCreateTree(path), tree);
        });
    }

    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            Tree<Sample> node = root.existingTree(path);
            if (node == null) {
                return SampleTree.empty();
            }
            return sampleTree(node, start, end, depth, limitPerNode);
        });
    }

    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            Tree<Sample> node = root.existingTree(path);
            if (node != null) {
                delete(node, start, end, depth, limitPerNode);
            }
        });
    }

    void save(@NotNull Tree<Sample> existing, @NotNull SampleTree added) {
        save(existing, added.samples());
        for (Map.Entry<String, SampleTree> entry : added.children.entrySet()) {
            save(existing.getOrCreateChild(entry.getKey()), entry.getValue());
        }
    }

    private static void save(@NotNull Tree<Sample> tree, @NotNull List<Sample> newSamples) {
        for (Sample s : newSamples) {
            replaceSampleIfNewer(tree, s);
        }
    }

    private static void replaceSampleIfNewer(@NotNull Tree<Sample> tree, @NotNull Sample sample) {
        Sample insertable = sample.withTimeSet();
        if (tree.value == null) {
            tree.value = insertable;
            return;
        }
        if (tree.value.isAfter(insertable)) {
            return;
        }
        tree.value = insertable;
    }

    private static SampleTree sampleTree(@NotNull Tree<Sample> tree, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        List<Sample> filtered = samples(tree, start, end, limitPerNode);

        if (depth != null && depth <= 0) {
            return new SampleTree(filtered);
        }

        Map<String, SampleTree> childTrees = new HashMap<>();
        Long newDepth = depth != null ? depth - 1 : null;
        for (Map.Entry<String, Tree<Sample>> e : tree.children.entrySet()) {
            SampleTree childTree = sampleTree(e.getValue(), start, end, newDepth, limitPerNode);
            // With a limit of zero, the nodes without samples are requested
            if (childTree.isEmpty() && (limitPerNode == null || limitPerNode > 0)) {
                continue;
            }
            childTrees.put(e.getKey(), childTree);
        }
        return new SampleTree(filtered, childTrees);
    }

    private static List<Sample> samples(@NotNull Tree<Sample> tree, @Nullable Instant start, @Nullable Instant end, @Nullable Long limit) {
        if (limit != null && limit < 1) {
            return Collections.emptyList();
        }

        if (sampleIsInInterval(tree.value, start, end)) {
            return Collections.singletonList(tree.value);
        }
        return Collections.emptyList();
    }

    private static void delete(@NotNull Tree<Sample> tree, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        // A node holds at most one sample, so a limit of zero deletes nothing, and any other limit deletes the sample
        boolean mayDelete = limitPerNode == null || limitPerNode > 0;
        if (mayDelete && sampleIsInInterval(tree.value, start, end)) {
            tree.value = null;
        }
        if (depth != null && depth <= 0) {
            return;
        }
        Long newDepth = depth != null ? depth - 1 : null;
        for (Tree<Sample> child : tree.children.values()) {
            delete(child, start, end, newDepth, limitPerNode);
        }
    }

    private static boolean sampleIsInInterval(@Nullable Sample sample, @Nullable Instant start, @Nullable Instant end) {
        if (sample == null) {
            return false;
        }
        start = Timestamp.withPrecision(start);
        end = Timestamp.withPrecision(end);

        if (start == null) {
            if (end == null) {
                // All time
                return true;
            }
            // From beginning of time to end (inclusive)
            return !sample.isAfter(end);
        }
        if (end == null) {
            // From start (exclusive) to end of time
            return sample.isAfter(start);
        }
        if (start.isAfter(end)) {
            // Reverse interval
            // End is inclusive, start is exclusive
            return !sample.isBefore(end) && sample.isBefore(start);
        }
        return sample.isAfter(start) && !sample.isAfter(end);
    }
}
