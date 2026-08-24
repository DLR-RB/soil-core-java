package soil.storage;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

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

    private final MutableSampleTree root = new MutableSampleTree();

    /**
     * Create an empty database that stores data in memory.
     */
    public InMemoryStorage() { }

    // MARK: Receiver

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

    // MARK: Provider

    public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return run(() -> {
            MutableSampleTree node = root.existingNode(path);
            if (node == null) {
                return SampleTree.empty();
            }
            return node.tree(start, end, depth, limitPerNode);
        });
    }

    // MARK: Storage

    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        return run(() -> {
            MutableSampleTree node = root.existingNode(path);
            if (node == null) {
                return;
            }
            node.delete(start, end, depth);
        });
    }
}

/**
 * A node in the data tree of InMemoryStorage.
 */
class MutableSampleTree {

    private final Map<String, MutableSampleTree> children = new HashMap<>();
    private final List<Sample> samples = new CopyOnWriteArrayList<>();

    // MARK: Tree mutation

    MutableSampleTree child(@NotNull String name) {
        return children.computeIfAbsent(name, k -> new MutableSampleTree());
    }

    void save(@NotNull List<Sample> samples) {
        for (Sample sample : samples) {
            insertSampleIntoHistory(sample);
        }
    }

    void save(@NotNull SampleTree tree) {
        save(tree.samples());
        for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
            child(entry.getKey()).save(entry.getValue());
        }
    }

    private void insertSampleIntoHistory(@NotNull Sample sample) {
        Sample insertable = sample.withTimeSet();
        if (samples.isEmpty() || samples.getLast().compareTo(insertable) <= 0) {
            samples.add(insertable);
        } else {
            // binary insert to keep samples sorted
            int index = Collections.binarySearch(samples, insertable);
            if (index < 0) {
                index = -index - 1;
            }
            samples.add(index, insertable);
        }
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

    /**
     * Provides the values in a date range.
     * <br>
     * The sort order of the result is:
     * - ascending, if `end = nil`
     * - descending, if `end != nil` and `start = nil`
     * - ascending, if `start < end`
     * - descending, if `start > end`
     *
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @param limit The maximum number of values to return (defaults to `nil`, e.g. no limit), applied in sort order
     * @return The values in the range, limit to the maximum count
     */
    List<Sample> samples(@Nullable Instant start, @Nullable Instant end, @Nullable Long limit) {
        if (start == null) {
            // No start provided, so use beginning of time
            if (end == null) {
                if (limit == null) {
                    // No start, end, or limit, so return the full history
                    return samples;
                }
                int theLimit = limit.intValue();
                if (theLimit >= samples.size()) {
                    return samples;
                }
                // Limit the full history, return in ascending order (already sorted correctly)
                return samples.subList(0, theLimit);
            }
            // No start, but end provided: descending order, end inclusive
            int endIndex = firstIndexAfter(end);
            return selectDescending(0, endIndex, limit);
        }

        if (end == null) {
            // Start, but no end, so return in ascending order
            int startIndex = firstIndexAfter(start);
            return selectAscending(startIndex, samples.size(), limit);
        }
        if (end.isBefore(start)) {
            // Reverse order requested
            // This case needs to be treated differently, due to start being exclusive and end inclusive
            return selectDescending(end, start, limit);
        }
        // Both start and end given in "correct" order, so return ascending
        int startIndex = firstIndexAfter(start);
        int endIndex = firstIndexAfter(end);
        return selectAscending(startIndex, endIndex, limit);
    }

    /**
     Select all samples between two indices in storage (ascending) order, limited to a maximum count.
     - Parameter range: The range to select from `history`
     - Parameter limit: The optional limit, applied from the lower end of the range
     */
    private List<Sample> selectAscending(int lowerBound, int upperBound, Long limit) {
        // Move the end index if the range needs to be limited
        if (limit == null) {
            return samples.subList(lowerBound, upperBound);
        }
        int limitedEndIndex = Math.min(upperBound, lowerBound + limit.intValue());
        return samples.subList(lowerBound, limitedEndIndex);
    }

    /**
     Select all samples between two indices in reverse (descending) order, limited to a maximum count.

     - Note: The lower bound is inclusive, while the upper bound is exclusive.
     - Parameter range: The range to select from `history`
     - Parameter limit: The optional limit, applied from the upper end of the range
     */
    private List<Sample> selectDescending(int lowerBound, int upperBound, Long limit) {
        // Move the higher index if the range needs to be limited
        if (limit == null) {
            return samples.subList(lowerBound, upperBound).reversed();
        }
        int limitedLowerIndex = Math.max(lowerBound, upperBound - limit.intValue());
        // Reverse the subsequence, because the order is expected to be descending
        return samples.subList(limitedLowerIndex, upperBound).reversed();
    }

    /**
     Select samples in the history in a date range in descending order, optionally limited to a maximum count.
     - Parameter start: The lower bound of the interval (inclusive)
     - Parameter end: The upper bound of the interval (exclusive)
     - Parameter limit: The optional count limit to apply, returning only the `limit` newest samples.
     */
    private List<Sample> selectDescending(@NotNull Instant start, @NotNull Instant end, @Nullable Long limit) {
        // The lower index of the subsequence is given by `start`
        // Start is inclusive, so we find the first index larger than or equal to `start`
        int lowerIndex = firstIndexAtOrAfter(start);
        // The higher index is given by `end`, but exclusive.
        // Since we need the index after the last included element, we select the first index larger than or equal to `end`
        int higherIndex = firstIndexAtOrAfter(end);
        // Now we select the subrange in descending order, with the limit applied from the higher index
        return selectDescending(lowerIndex, higherIndex, limit);
    }

    private int firstIndexAfter(@NotNull Instant timestamp) {
        int low = 0, high = samples.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (!samples.get(mid).isAfter(timestamp)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private int firstIndexAtOrAfter(@NotNull Instant timestamp) {
        int low = 0, high = samples.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (samples.get(mid).isBefore(timestamp)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    void delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        deleteSamples(start, end);
        Long newDepth = depth != null ? depth - 1 : null;
        for (MutableSampleTree child : children.values()) {
            child.delete(start, end, newDepth);
        }
    }

    /**
     *
     * @param start The start of the interval to delete (exclusive, null indicates beginning of time)
     * @param end The end of the interval to delete (inclusive, null indicates end of time)
     */
    void deleteSamples(@Nullable Instant start, @Nullable Instant end) {
        int from = 0, to = samples.size();

        if (isReverseOrder(start, end)) {
            if (end != null) {
                from = firstIndexAtOrAfter(end); // End is inclusive
            }
            if (start != null) {
                to = firstIndexAtOrAfter(start); // Start is exclusive
            }
        } else {
            if (start != null) {
                from = firstIndexAfter(start); // Start is exclusive
            }
            if (end != null) {
                to = firstIndexAfter(end); // End is inclusive
            }
        }

        samples.subList(from, to).clear();
    }

    private boolean isReverseOrder(@Nullable Instant start, @Nullable Instant end) {
        if (start == null) {
            return false;
        }
        if (end == null) {
            return false;
        }
        return start.isAfter(end);
    }
}
