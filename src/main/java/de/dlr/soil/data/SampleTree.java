package de.dlr.soil.data;

import java.time.Instant;
import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tree structure containing timestamped values (samples).
 * <p>
 * Each node stores a list of samples and a map of child nodes indexed by path component.
 * <p>
 * A tree is a plain container: Methods like {@code add}, {@code addChild} and {@code append} keep the
 * samples in the order in which they are added, and don't check their timestamps.
 * A node should hold only one sample per timestamp (samples without a timestamp count as having the same one).
 * Storages and decoders ensure this, and {@link #removeDuplicateSamples()} can be used to do so explicitly.
 */
public class SampleTree extends BaseTree<List<Sample>, SampleTree> {

    // MARK: BaseTree requirements

    @Override
    protected @NotNull SampleTree self() {
        return this;
    }

    @Override
    protected @NotNull SampleTree create(@Nullable List<Sample> value, @NotNull Map<String, SampleTree> children) {
        if (value == null) {
            return new SampleTree(new ArrayList<>(), new HashMap<>());
        }
        return new SampleTree(value, children);
    }

    @Override
    protected boolean valueIsEmpty(@NotNull List<Sample> value) {
        return value.isEmpty();
    }

    @Override
    protected @NotNull List<Sample> mergeValue(@NotNull List<Sample> value) {
        if (this.value == null) {
            this.value = new ArrayList<>();
        }
        this.value.addAll(value);
        return this.value;
    }

    @Override
    protected @NotNull String describeValue(@NotNull List<Sample> value) {
        return value.size() + " samples";
    }

    @Override
    protected void addDescription(@NotNull List<Sample> value, @NotNull StringBuilder builder, @NotNull String indent) {
        builder.append(value.size());
        builder.append(" samples:\n");
        String newIndent = indent + "  ";
        for (Sample sample: value) {
            builder.append(newIndent);
            builder.append(sample.toString());
            builder.append("\n");
        }
    }

    // MARK: Constructors

    /**
     * Create an empty tree
     * @return An empty sample tree
     */
    public static SampleTree empty() {
        return new SampleTree();
    }

    /**
     * Create an empty tree (no samples, no children).
     */
    public SampleTree() {
        this(new ArrayList<>(), new HashMap<>());
    }

    /**
     * Create a tree with a value at the root without a timestamp.
     *
     * @param value the value at the root
     */
    public SampleTree(@NotNull Value value) {
        this(value, null, new HashMap<>());
    }

    /**
     * Create a tree with a value at the root and optional timestamp.
     *
     * @param value the value at the root
     * @param time the optional timestamp
     */
    public SampleTree(@NotNull Value value, @Nullable Instant time) {
        this(new Sample(value, time));
    }

    /**
     * Create a tree with a value at the root and optional timestamp and children.
     *
     * @param value the Value at the root
     * @param timestamp the optional timestamp
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Value value, @Nullable Instant timestamp, @NotNull Map<String, SampleTree> children) {
        this(new Sample(value, timestamp), children);
    }

    /**
     * Create a tree with a sample at the root.
     *
     * @param sample the sample at the root
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Sample sample, @NotNull Map<String, SampleTree> children) {
        this(new ArrayList<>(Collections.singleton(sample)), children);
    }

    /**
     * Create a tree with a sample at the root and no children.
     *
     * @param sample the sample at the root
     */
    public SampleTree(Sample sample) {
        this(sample, new HashMap<>());
    }

    /**
     * Create a tree with given samples.
     *
     * @param samples the list of samples at the root node
     */
    public SampleTree(@NotNull List<Sample> samples) {
        this(samples, new HashMap<>());
    }

    /**
     * Create a tree with children.
     *
     * @param children The children of the tree
     */
    public SampleTree(@NotNull Map<String, SampleTree> children) {
        this(new ArrayList<>(), children);
    }

    /**
     * Create a tree with given samples and child nodes.
     *
     * @param samples  the list of samples at this node
     * @param children the map of child nodes
     */
    public SampleTree(@NotNull List<Sample> samples, @NotNull Map<String, SampleTree> children) {
        super(samples, children);
    }

    // MARK: Mutation methods

    /**
     * Add a value to the list of samples
     * @param value The value to add
     */
    public void add(@NotNull Value value) {
        append(new Sample(value));
    }

    /**
     * Add a value to the list of samples
     * @param value The value to add
     * @param time The optional timestamp of the value
     */
    public void add(@NotNull Value value, @Nullable Instant time) {
        append(new Sample(value, time));
    }

    /**
     * Add a sample at the end of the existing samples
     *
     * @param sample The sample to add
     */
    public void append(Sample sample) {
        assert value != null;
        value.add(sample);
    }

    /**
     * Add all samples of a list to the existing samples
     *
     * @param samples The list of samples to append.
     */
    public void extend(List<Sample> samples) {
        assert this.value != null;
        this.value.addAll(samples);
    }

    /**
     * Insert a sample into the existing samples, so that the samples remain sorted by timestamp.
     * An existing sample with the same timestamp is replaced.
     * A sample without a timestamp is set to the current time.
     * Requires the existing samples to be sorted, otherwise the result will not be sorted.
     * @param sample The sample to insert
     */
    public void insertIntoSortedSamples(@NotNull Sample sample) {
        Sample insertable = sample.withTimeSet();
        if (value == null) {
            value = new ArrayList<>(1);
            value.add(insertable);
            return;
        }
        if (value.isEmpty() || value.getLast().compareTo(insertable) < 0) {
            value.add(insertable);
            return;
        }
        // binary insert to keep samples sorted
        int index = Collections.binarySearch(value, insertable);
        if (index >= 0) {
            // A node holds only one sample for each timestamp
            value.set(index, insertable);
        } else {
            value.add(-index - 1, insertable);
        }
    }

    /**
     * Insert a list of samples into the existing samples, so that the samples remain sorted by timestamp.
     * Existing samples with the same timestamps are replaced.
     * If several of the new samples have the same timestamp (or none), then only the last one is inserted.
     * Requires the existing samples to be sorted, otherwise the result will not be sorted.
     * @param samples The samples to insert
     */
    public void insertIntoSortedSamples(@NotNull List<Sample> samples) {
        for (Sample sample : latestPerTimestamp(samples)) {
            insertIntoSortedSamples(sample);
        }
    }

    /**
     * Insert all samples of a tree into this tree, keeping all samples sorted by timestamp.
     * Requires all samples in the existing tree to be sorted, otherwise the result will not be sorted.
     * @param tree The tree to insert
     */
    public void insertIntoSortedTree(@NotNull SampleTree tree) {
        insertIntoSortedSamples(tree.samples());
        for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
            getOrCreateChild(entry.getKey()).insertIntoSortedTree(entry.getValue());
        }
    }

    /**
     * Inserts samples into the tree at the given path.
     * <p>
     * If the path does not exist, intermediate nodes are created.
     * The new samples are appended to any existing samples (not sorted).
     * </p>
     *
     * @param samplesToAdd the samples to add
     * @param path         the path where the samples should be inserted
     */
    public void insert(List<Sample> samplesToAdd, Path path) {
        getOrCreateTree(path).extend(samplesToAdd);
    }

    /**
     * Add a child with a value
     * @param name The name of the child to add
     * @param value The value to add
     */
    public void addChild(@NotNull String name, @NotNull Value value) {
        addChild(name, value, null);
    }

    /**
     * Add a child with a value
     * @param name The name of the child to add
     * @param value The value to add
     * @param time The time of the value
     */
    public void addChild(@NotNull String name, @NotNull Value value, @Nullable Instant time) {
        addChild(name, new Sample(value, time));
    }

    /**
     * Add a child with a sample
     * @param name The name of the child
     * @param sample The value of the sample
     */
    public void addChild(@NotNull String name, @NotNull Sample sample) {
        SampleTree child = getOrCreateChild(name);
        child.append(sample);
    }

    /**
     * Keep only the last sample for each timestamp, at this node and in all child nodes.
     * <br>
     * All samples without a timestamp are considered to have the same timestamp.
     * The order of the remaining samples is preserved.
     */
    public void removeDuplicateSamples() {
        if (value != null) {
            value = latestPerTimestamp(value);
        }
        for (SampleTree child : children.values()) {
            child.removeDuplicateSamples();
        }
    }

    /**
     * Select the last sample for each timestamp.
     * @param samples The samples to filter
     * @return The remaining samples in their original order, or the original list, if there are no duplicates
     */
    private static @NotNull List<Sample> latestPerTimestamp(@NotNull List<Sample> samples) {
        if (samples.size() < 2) {
            return samples;
        }
        Set<Instant> timestamps = new HashSet<>();
        List<Sample> result = new ArrayList<>(samples.size());
        for (int i = samples.size() - 1; i >= 0; i--) {
            Sample sample = samples.get(i);
            if (timestamps.add(sample.timestamp())) {
                result.add(sample);
            }
        }
        if (result.size() == samples.size()) {
            return samples;
        }
        Collections.reverse(result);
        return result;
    }

    // MARK: Accessors

    /**
     * Returns the mutable list of samples at this node.
     *
     * @return The samples at this node
     */
    public @NotNull List<Sample> samples() {
        assert value != null;
        return value;
    }

    /**
     * Counts the number of nodes in this tree (including children)
     * that contain at least one sample.
     *
     * @return number of nodes with samples
     */
    public int numberOfNodesWithSamples() {
        int count = samples().isEmpty() ? 0 : 1;
        for (SampleTree child : children.values()) {
            count += child.numberOfNodesWithSamples();
        }
        return count;
    }

    /**
     * The most recent value at the top node of this tree
     * - Note: If the samples contain future values, then those will be returned as well
     * @return The value of the sample with the largest timestamp, where null indicates end of time
     */
    public @Nullable Value newestValue() {
        Sample newest = newestSample();
        if (newest == null) {
            return null;
        }
        return newest.value();
    }

    /**
     * The most recent sample at the top node of this tree
     * - Note: If the samples contain future values, then those will be returned as well
     * @return The most recent sample
     */
    public @Nullable Sample newestSample() {
        return samples().stream().max(Comparator.naturalOrder()).orElse(null);
    }

    /**
     * The sample at this node with the closest timestamp before the current time.
     * <br>
     * If samples exist without a timestamp set, then the first one is returned
     * @return The newest sample closest to the current time
     */
    public @Nullable Sample currentSample() {
        Instant now = Timestamp.withPrecision(Instant.now());
        @Nullable Sample result = null;
        for (Sample sample : samples()) {
            Instant timestamp = sample.timestamp();
            if (timestamp == null) {
                // If a sample has no timestamp, then it is treated as the current time
                return sample;
            }
            if (timestamp.isAfter(now)) {
                // Samples in the future are skipped
                continue;
            }
            if (result != null) {
                Instant previous = result.timestamp();
                if (previous.isAfter(timestamp)) {
                    // No value selected previously, or already closer to now
                    continue;
                }
            }
            // Closer match found
            result = sample;
        }
        return result;
    }

    /**
     * The value of the sample at this node with the closest timestamp before the current time.
     * <br>
     * If samples exist without a timestamp set, then the value of the first match is returned
     * @return The value of the current sample
     */
    public @Nullable Value currentValue() {
        Sample current = currentSample();
        if (current != null) {
            return current.value();
        }
        return null;
    }

    /**
     * Get a sample tree limited to a time interval, depth and sample count.
     * The tree must be sorted for the retrieval to work as expected.
     * <br>
     * The sort order of the result is:
     * - descending, if `start = nil`
     * - ascending, if `start` is set and `end = nil`
     * - ascending, if `start` is smaller than `end`
     * - descending, if `start` is larger than `end`
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @param depth The maximum number of levels to include in the tree
     * @param limitPerNode The maximum number of values to return (defaults to `nil`, e.g. no limit), applied in sort order
     * @return The tree according to the requested parameters
     */
    public @NotNull SampleTree tree(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        List<Sample> filtered = samples(start, end, limitPerNode);

        if (depth != null && depth <= 0) {
            return new SampleTree(filtered);
        }

        Map<String, SampleTree> childTrees = new HashMap<>();
        Long newDepth = depth != null ? depth - 1 : null;
        for (Map.Entry<String, SampleTree> e : children.entrySet()) {
            childTrees.put(e.getKey(), e.getValue().tree(start, end, newDepth, limitPerNode));
        }
        return new SampleTree(filtered, childTrees);
    }

    /**
     * Provides the values in a date range.
     * The samples must be sorted.
     * <br>
     * The sort order of the result is:
     * - descending, if `start = nil`
     * - ascending, if `start` is set and `end = nil`
     * - ascending, if `start` is smaller than `end`
     * - descending, if `start` is larger than `end`
     *
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @param limit The maximum number of values to return (defaults to `nil`, e.g. no limit), applied in sort order
     * @return The values in the range, limit to the maximum count
     */
    public @NotNull List<Sample> samples(@Nullable Instant start, @Nullable Instant end, @Nullable Long limit) {
        if (value == null) {
            return new ArrayList<>();
        }
        if (limit != null && limit <= 0) {
            // Negative counts are treated as zero
            return new ArrayList<>();
        }
        Range range = range(start, end);
        if (range.descending()) {
            return selectDescending(range.lower(), range.upper(), limit);
        }
        return selectAscending(range.lower(), range.upper(), limit);
    }

    /**
     * The indices of the selected samples, and the order in which they are selected.
     * @param lower The index of the first sample in the range (inclusive)
     * @param upper The index after the last sample in the range (exclusive)
     * @param descending `true`, if the samples are selected from the upper end (newest first)
     */
    private record Range(int lower, int upper, boolean descending) {}

    /**
     * Select the samples of an interval, according to the table in the specification (Messages.md):
     * - No start: Descending, up to `end` (inclusive), or all samples if `end` is also missing
     * - Only start: Ascending, after `start` (exclusive)
     * - `start` before `end`: Ascending, after `start` (exclusive) up to `end` (inclusive)
     * - `start` after `end`: Descending, from `end` (inclusive) to `start` (exclusive)
     * - `start` equal to `end`: No samples
     */
    private @NotNull Range range(@Nullable Instant start, @Nullable Instant end) {
        start = Timestamp.withPrecision(start);
        end = Timestamp.withPrecision(end);
        int size = value == null ? 0 : value.size();
        if (start == null) {
            if (end == null) {
                return new Range(0, size, true);
            }
            return new Range(0, firstIndexAfter(end), true);
        }
        if (end == null) {
            return new Range(firstIndexAfter(start), size, false);
        }
        if (end.isBefore(start)) {
            return new Range(firstIndexAtOrAfter(end), firstIndexAtOrAfter(start), true);
        }
        return new Range(firstIndexAfter(start), firstIndexAfter(end), false);
    }

    /**
     * Select all samples between two indices in storage (ascending) order, limited to a maximum count.
     * @param lowerBound The lower index to select from `samples` (inclusive)
     * @param upperBound The upper index to select from `samples` (exclusive)
     * @param limit The optional limit, applied from the lower end of the range
     */
    private @NotNull List<Sample> selectAscending(int lowerBound, int upperBound, Long limit) {
        if (value == null) {
            return new ArrayList<>();
        }
        // Move the end index if the range needs to be limited
        int limitedEndIndex = upperBound;
        if (limit != null && limit < upperBound - lowerBound) {
            limitedEndIndex = lowerBound + limit.intValue();
        }
        // Copy the range, so that the result is independent of later modifications
        return new ArrayList<>(value.subList(lowerBound, limitedEndIndex));
    }

    /**
     * Select all samples between two indices in reverse (descending) order, limited to a maximum count.
     * @param lowerBound The lower index to select from `samples` (inclusive)
     * @param upperBound The upper index to select from `samples` (exclusive)
     * @param limit The optional limit, applied from the upper end of the range
     */
    private @NotNull List<Sample> selectDescending(int lowerBound, int upperBound, Long limit) {
        if (value == null) {
            return new ArrayList<>();
        }
        // Move the higher index if the range needs to be limited
        int limitedLowerIndex = lowerBound;
        if (limit != null && limit < upperBound - lowerBound) {
            limitedLowerIndex = upperBound - limit.intValue();
        }
        // Copy and reverse the subsequence, because the order is expected to be descending
        List<Sample> result = new ArrayList<>(value.subList(limitedLowerIndex, upperBound));
        Collections.reverse(result);
        return result;
    }

    private int firstIndexAfter(@NotNull Instant timestamp) {
        if (value == null) {
            return 0;
        }
        int low = 0, high = value.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (!value.get(mid).isAfter(timestamp)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private int firstIndexAtOrAfter(@NotNull Instant timestamp) {
        if (value == null) {
            return 0;
        }
        int low = 0, high = value.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (value.get(mid).isBefore(timestamp)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    // MARK: Deletion

    /**
     * Delete all samples in an interval up to a given depth
     * @param start The start of the interval to delete (exclusive, null indicates beginning of time)
     * @param end The end of the interval to delete (inclusive, null indicates end of time)
     * @param depth The number of levels to descend into the tree for deletion
     */
    public void delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        delete(start, end, depth, null);
    }

    /**
     * Delete all samples at this node within an interval.
     * @param start The start of the interval to delete (exclusive, null indicates beginning of time)
     * @param end The end of the interval to delete (inclusive, null indicates end of time)
     */
    public void deleteSamples(@Nullable Instant start, @Nullable Instant end) {
        deleteSamples(start, end, null);
    }

    /**
     * Delete samples in an interval up to a given depth
     * @param start The start of the interval to delete (exclusive, null indicates beginning of time)
     * @param end The end of the interval to delete (inclusive, null indicates end of time)
     * @param depth The number of levels to descend into the tree for deletion
     * @param limit The maximum number of samples to delete at each node, in the order of a request (null deletes all samples in the interval)
     */
    public void delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limit) {
        deleteSamples(start, end, limit);
        if (depth != null && depth <= 0) {
            return;
        }
        Long newDepth = depth != null ? depth - 1 : null;
        for (SampleTree child : children.values()) {
            child.delete(start, end, newDepth, limit);
        }
    }

    /**
     * Delete samples at this node within an interval.
     * The samples must be sorted, otherwise the deletion may miss samples or delete the wrong samples.
     * @param start The start of the interval to delete (exclusive, null indicates beginning of time)
     * @param end The end of the interval to delete (inclusive, null indicates end of time)
     * @param limit The maximum number of samples to delete, selected in the same order as for requests (null deletes all samples in the interval)
     */
    public void deleteSamples(@Nullable Instant start, @Nullable Instant end, @Nullable Long limit) {
        if (value == null) {
            return;
        }
        if (limit != null && limit <= 0) {
            // Negative counts are treated as zero
            return;
        }
        Range range = range(start, end);
        int from = range.lower();
        int to = range.upper();
        if (limit != null && limit < to - from) {
            if (range.descending()) {
                from = to - limit.intValue();
            } else {
                to = from + limit.intValue();
            }
        }
        value.subList(from, to).clear();
    }
}
