package soil.storage;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Storage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;

/**
 * A storage implementation that only keeps the most recent value
 */
public class CurrentStateStorage implements Storage {

    private final MutableSampleTree root = new MutableSampleTree();

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public CurrentStateStorage() { }

    public CompletableFuture<Void> receive(@NotNull List<Sample> samples, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            root.findOrCreateNode(path).save(samples);
        }, executor);
    }

    public CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            root.findOrCreateNode(path).save(tree);
        }, executor);
    }

    public CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return CompletableFuture.supplyAsync(() -> {
            MutableSampleTree node = root.existingNode(path);
            if (node == null) {
                return SampleTree.empty();
            }
            return node.tree(start, end, depth, limitPerNode);
        }, executor);
    }

    public CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        return CompletableFuture.runAsync(() -> {
            MutableSampleTree node = root.existingNode(path);
            if (node != null) {
                node.delete(start, end, depth);
            }
        }, executor);
    }
}

/**
 * A node in the data tree of CurrentStateStorage.
 * The node only stores a single sample (the most recent one)
 */
class MutableSampleTree {

    private final Map<String, MutableSampleTree> children = new HashMap<>();
    private @Nullable Sample sample;

    // -----------------------
    // Tree mutation methods
    // -----------------------

    MutableSampleTree child(@NotNull String name) {
        return children.computeIfAbsent(name, k -> new MutableSampleTree());
    }

    void save(@NotNull List<Sample> newSamples) {
        for (Sample s : newSamples) {
            replaceSampleIfNewer(s);
        }
    }

    void save(@NotNull SampleTree tree) {
        save(tree.getSamples());
        for (Map.Entry<String, SampleTree> entry : tree.getChildren().entrySet()) {
            child(entry.getKey()).save(entry.getValue());
        }
    }

    private void replaceSampleIfNewer(@NotNull Sample sample) {
        if (sample == null) {
            return;
        }
        if (this.sample == null) {
            this.sample = sample;
            return;
        }
        if (this.sample.timestamp().isAfter(this.sample.timestamp())) {
            return;
        }
        this.sample = sample;
    }

    MutableSampleTree findOrCreateNode(@NotNull Path path) {
        MutableSampleTree node = this;
        for (String p : path.getComponents()) {
            node = node.child(p);
        }
        return node;
    }

    MutableSampleTree existingNode(@NotNull Path path) {
        MutableSampleTree node = this;
        for (String p : path.getComponents()) {
            node = node.children.get(p);
            if (node == null) {
                return null;
            }
        }
        return node;
    }

    SampleTree tree(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        List<Sample> filtered = samples(start, end, limitPerNode);

        if (depth != null && depth == 0) {
            return new SampleTree(filtered);
        }

        Map<String, SampleTree> childTrees = new HashMap<>();
        Long newDepth = depth != null ? depth - 1 : null;
        for (Map.Entry<String, MutableSampleTree> e : children.entrySet()) {
            childTrees.put(e.getKey(), e.getValue().tree(start, end, newDepth, limitPerNode));
        }
        return new SampleTree(filtered, childTrees);
    }

    List<Sample> samples(@Nullable Instant start, @Nullable Instant end, @Nullable Long limit) {
        if (limit != null && limit < 1) {
            return Collections.emptyList();
        }

        if (sample != null && sampleIsInInterval(start, end)) {
            return Collections.singletonList(sample);
        }
        return Collections.emptyList();
    }


    void delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        if (sampleIsInInterval(start, end)) {
            sample = null;
        }
        Long newDepth = depth != null ? depth - 1 : null;
        for (MutableSampleTree child : children.values()) {
            child.delete(start, end, newDepth);
        }
    }

    private boolean sampleIsInInterval(@Nullable Instant start, @Nullable Instant end) {
        if (sample == null) {
            return false;
        }
        Instant current = sample.timestamp();

        if (start == null) {
            if (end == null) {
                // All time
                return true;
            }
            // From beginning of time to end (inclusive)
            return !current.isAfter(end);
        }
        if (end == null) {
            // From start (exclusive) to end of time
            return current.isAfter(start);
        }
        if (start.isAfter(end)) {
            // Reverse interval
            // End is inclusive, start is exclusive
            return !current.isBefore(end) && current.isBefore(start);
        }
        return current.isAfter(start) && !current.isAfter(end);
    }
}
