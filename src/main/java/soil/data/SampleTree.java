package soil.data;

import java.time.Instant;
import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tree structure containing timestamped values (samples).
 * <p>
 * Each node stores a list of samples and a map of child nodes indexed by path component.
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
        this(value, null, Map.of());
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
        this(sample, Map.of());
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

    // MARK: Mutation methods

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
     * Inserts samples into the tree at the given path.
     * <p>
     * If the path does not exist, intermediate nodes are created.
     * The new samples are appended to any existing samples.
     * </p>
     *
     * @param samplesToAdd the samples to add
     * @param path         the path where the samples should be inserted
     */
    public void insert(List<Sample> samplesToAdd, Path path) {
        getOrCreateTree(path).extend(samplesToAdd);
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
        Instant now = Instant.now();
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

    // MARK: Standard Interfaces

}
