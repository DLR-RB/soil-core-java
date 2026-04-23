package soil.primitives;

import java.time.Instant;
import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tree structure containing timestamped values (samples).
 * <p>
 * Each node stores a list of samples and a map of child nodes indexed by path component.
 * </p>
 */
public record SampleTree(
        @NotNull List<Sample> samples,
        @NotNull Map<String, SampleTree> children
) {
    // -------------------------------------------------------------------------
    // Constructors
    // -------------------------------------------------------------------------

    /**
     * Create a tree with given samples and child nodes.
     *
     * @param samples the list of samples at the root node
     * @param children the map of child nodes by path component
     */
    public SampleTree {
        // Defensive copy to ensure immutability
        samples = List.copyOf(samples);
        children = Map.copyOf(children);
    }

    /**
     * Create a tree with given samples.
     *
     * @param samples the list of samples at the root node
     */
    public SampleTree(@NotNull List<Sample> samples) {
        // Defensive copy to ensure immutability
        this(samples, Collections.emptyMap());
    }

    /**
     * Create an empty tree (no samples, no children).
     */
    public SampleTree() {
        this(Collections.emptyList(), Collections.emptyMap());
    }

    /**
     * Create a tree with a value at the root and optional timestamp and children.
     *
     * @param value the Value at the root
     * @param timestamp the optional timestamp (defaults to Instant.now())
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Value value, @Nullable Instant timestamp, @NotNull Map<String, SampleTree> children) {
        this(Collections.singletonList(new Sample(value, timestamp)),
             Collections.unmodifiableMap(new HashMap<>(children)));
    }

    /**
     * Create a tree with a value at the root and optional timestamp.
     *
     * @param value the value at the root
     * @param timestamp the optional timestamp
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Value value, @Nullable Instant time) {
        this(Collections.singletonList(new Sample(value, time)));
    }

    /**
     * Create a tree with a value at the root without a timestamp.
     *
     * @param value the value at the root
     */
    public SampleTree(@NotNull Value value) {
        this(value, Instant.now(), Map.of());
    }

    /**
     * Create a tree with a sample at the root.
     *
     * @param sample the sample at the root
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Sample sample, @NotNull Map<String, SampleTree> children) {
        this(Collections.singletonList(sample),
             Collections.unmodifiableMap(new HashMap<>(children)));
    }

    /**
     * Overload: create a tree with a sample at the root and no children.
     *
     * @param sample the sample at the root
     */
    public SampleTree(Sample sample) {
        this(sample, Map.of());
    }

    // MARK: Computed properties

    /**
     * Returns true if this tree and all children contain no samples.
     *
     * @return true if the tree is empty
     */
    public boolean isEmpty() {
        if (!samples.isEmpty()) {
            return false;
        }
        return children.values().stream().allMatch(SampleTree::isEmpty);
    }

    /** Returns an empty tree (no samples, no children). */
    public static SampleTree empty() {
        return new SampleTree();
    }

    /**
     * Counts the number of nodes in this tree (including children)
     * that contain at least one sample.
     *
     * @return number of nodes with samples
     */
    public int numberOfNodesWithSamples() {
        int count = samples.isEmpty() ? 0 : 1;
        for (SampleTree child : children.values()) {
            count += child.numberOfNodesWithSamples();
        }
        return count;
    }

    // MARK: Standard Interfaces

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof SampleTree other)) {
            return false;
        }
        return samples.equals(other.samples) && children.equals(other.children);
    }

    @Override
    public int hashCode() {
        return Objects.hash(samples, children);
    }

    @Override
    public String toString() {
        return "Tree(" + contentDescription() + ")";
    }

    String contentDescription() {
        String result = "";
        if (!samples.isEmpty()) {
            result += samples.size() + " samples";
        }
        if (!children.isEmpty()) {
            result += children.size() + " children";
        }
        return result;
    }
}
