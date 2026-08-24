package soil.storage;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Storage;
import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.utils.Actor;

/**
 * A storage implementation that only keeps the most recent value
 */
public class CurrentStateStorage extends Actor implements Storage {

    private final CurrentSampleTreeNode root = new CurrentSampleTreeNode();

    /**
     * Create an empty storage that saves only the most recent value
     */
    public CurrentStateStorage() { }

    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return run(() -> {
            root.findOrCreateNode(path).save(samples);
        });
    }

    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return run(() -> {
            root.findOrCreateNode(path).save(tree);
        });
    }

    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            CurrentSampleTreeNode node = root.existingNode(path);
            if (node == null) {
                return SampleTree.empty();
            }
            return node.tree(start, end, depth, limitPerNode);
        });
    }

    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        return run(() -> {
            CurrentSampleTreeNode node = root.existingNode(path);
            if (node != null) {
                node.delete(start, end, depth);
            }
        });
    }
}

/**
 * A node in the data tree of CurrentStateStorage.
 * The node only stores a single sample (the most recent one)
 */
class CurrentSampleTreeNode {

    private final Map<String, CurrentSampleTreeNode> children = new HashMap<>();
    private @Nullable Sample sample;

    // MARK: Tree mutation methods

    CurrentSampleTreeNode child(@NotNull String name) {
        return children.computeIfAbsent(name, k -> new CurrentSampleTreeNode());
    }

    void save(@NotNull List<Sample> newSamples) {
        for (Sample s : newSamples) {
            replaceSampleIfNewer(s);
        }
    }

    void save(@NotNull SampleTree tree) {
        save(tree.samples());
        for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
            child(entry.getKey()).save(entry.getValue());
        }
    }

    private void replaceSampleIfNewer(@NotNull Sample sample) {
        Sample insertable = sample.withTimeSet();
        if (this.sample == null) {
            this.sample = insertable;
            return;
        }
        if (this.sample.isAfter(insertable)) {
            return;
        }
        this.sample = insertable;
    }

    CurrentSampleTreeNode findOrCreateNode(@NotNull Path path) {
        CurrentSampleTreeNode node = this;
        for (String p : path.getComponents()) {
            node = node.child(p);
        }
        return node;
    }

    CurrentSampleTreeNode existingNode(@NotNull Path path) {
        CurrentSampleTreeNode node = this;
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
        for (Map.Entry<String, CurrentSampleTreeNode> e : children.entrySet()) {
            SampleTree childTree = e.getValue().tree(start, end, newDepth, limitPerNode);
            if (childTree.isEmpty()) {
                continue;
            }
            childTrees.put(e.getKey(), childTree);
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
        for (CurrentSampleTreeNode child : children.values()) {
            child.delete(start, end, newDepth);
        }
    }

    private boolean sampleIsInInterval(@Nullable Instant start, @Nullable Instant end) {
        if (sample == null) {
            return false;
        }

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
