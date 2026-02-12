package soil.storage;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import soil.components.Storage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;

/**
 * A simple in-memory storage that keeps all values in memory.
 */
public class InMemoryStorage implements Storage {

    private final MutableSampleTree root = new MutableSampleTree();

    public InMemoryStorage() { }

    // -----------------------
    // Internal receive methods
    // -----------------------

    private void receiveInternal(List<Sample> samples, Path path) {
        root.findOrCreateNode(path).save(samples);
    }

    private void receiveInternal(SampleTree tree, Path path) {
        root.findOrCreateNode(path).save(tree);
    }

    private void deleteInternal(Path path, Instant start, Instant end, Long depth) {
        MutableSampleTree node = root.existingNode(path);
        if (node != null) {
            node.delete(start, end, depth);
        }
    }

    // -----------------------
    // Async public API
    // -----------------------

    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        return CompletableFuture.runAsync(() -> receiveInternal(samples, path));
    }

    public CompletableFuture<Void> receive(SampleTree tree, Path path) {
        return CompletableFuture.runAsync(() -> receiveInternal(tree, path));
    }

    public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        return CompletableFuture.supplyAsync(() -> {
            MutableSampleTree node = root.existingNode(path);
            return node != null ? node.tree(start, end, depth, limitPerNode) : SampleTree.empty();
        });
    }

    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        return CompletableFuture.runAsync(() -> deleteInternal(path, start, end, depth));
    }
}

/**
 * A node in the data tree of InMemoryStorage.
 */
class MutableSampleTree {

    private final Map<String, MutableSampleTree> children = new HashMap<>();
    private final List<Sample> samples = new CopyOnWriteArrayList<>();

    // -----------------------
    // Tree mutation methods
    // -----------------------

    MutableSampleTree child(String name) {
        return children.computeIfAbsent(name, k -> new MutableSampleTree());
    }

    void save(List<Sample> newSamples) {
        for (Sample s : newSamples) insertSampleIntoHistory(s);
    }

    void save(SampleTree tree) {
        save(tree.getSamples());
        for (Map.Entry<String, SampleTree> entry : tree.getChildren().entrySet()) {
            child(entry.getKey()).save(entry.getValue());
        }
    }

    private void insertSampleIntoHistory(Sample sample) {
        if (samples.isEmpty() || samples.get(samples.size() - 1).compareTo(sample) <= 0) {
            samples.add(sample);
        } else {
            // binary insert to keep samples sorted
            int index = Collections.binarySearch(samples, sample);
            if (index < 0) index = -index - 1;
            samples.add(index, sample);
        }
    }

    MutableSampleTree findOrCreateNode(Path path) {
        MutableSampleTree node = this;
        for (String p : path.getComponents()) {
            node = node.child(p);
        }
        return node;
    }

    MutableSampleTree existingNode(Path path) {
        MutableSampleTree node = this;
        for (String p : path.getComponents()) {
            node = node.children.get(p);
            if (node == null) return null;
        }
        return node;
    }

    SampleTree tree(Instant start, Instant end, Long depth, Long limitPerNode) {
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

    List<Sample> samples(Instant start, Instant end, Long limit) {
        int from = 0, to = samples.size();
        if (start != null) {
            from = firstIndexAfter(start);
        }
        if (end != null) {
            to = firstIndexAfter(end);
        }
        List<Sample> sub = samples.subList(from, to);
        if (limit != null && sub.size() > limit) {
            sub = sub.subList(0, limit.intValue());
        }
        return new ArrayList<>(sub);
    }

    private int firstIndexAfter(Instant timestamp) {
        int low = 0, high = samples.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (!samples.get(mid).timestamp().isAfter(timestamp)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    void delete(Instant start, Instant end, Long depth) {
        deleteSamples(start, end);
        Long newDepth = depth != null ? depth - 1 : null;
        for (MutableSampleTree child : children.values()) {
            child.delete(start, end, newDepth);
        }
    }

    void deleteSamples(Instant start, Instant end) {
        int from = 0, to = samples.size();

        if (start != null) {
            from = firstIndexAfter(start);
        }
        if (end != null) {
            to = firstIndexAfter(end);
        }
        samples.subList(from, to).clear();
    }
}
