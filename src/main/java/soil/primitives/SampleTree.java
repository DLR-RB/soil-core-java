package soil.primitives;

import java.time.Instant;
import java.util.*;

/**
 * A tree structure containing timestamped values (samples).
 * <p>
 * Each node stores a list of samples and a map of child nodes indexed by path component.
 * </p>
 */
public record SampleTree(
        List<Sample> samples,
        Map<String, SampleTree> children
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
        samples = samples != null ? List.copyOf(samples) : List.of();
        children = children != null
                ? Map.copyOf(children)
                : Map.of();
    }

    /**
     * Create a tree with given samples.
     *
     * @param samples the list of samples at the root node
     */
    public SampleTree(List<Sample> samples) {
        // Defensive copy to ensure immutability
        this(samples, null);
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
    public SampleTree(Value value, Instant timestamp, Map<String, SampleTree> children) {
        this(Collections.singletonList(new Sample(value, timestamp)),
             Collections.unmodifiableMap(new HashMap<>(children)));
    }

    /**
     * Overload: create a tree with a value at the root and current timestamp.
     *
     * @param value the Value at the root
     */
    public SampleTree(Value value) {
        this(value, Instant.now(), Map.of());
    }

    /**
     * Create a tree with a sample at the root.
     *
     * @param sample the Sample at the root
     * @param children child nodes of this tree
     */
    public SampleTree(Sample sample, Map<String, SampleTree> children) {
        this(Collections.singletonList(sample),
             Collections.unmodifiableMap(new HashMap<>(children)));
    }

    /**
     * Overload: create a tree with a sample at the root and no children.
     *
     * @param sample the Sample at the root
     */
    public SampleTree(Sample sample) {
        this(sample, Map.of());
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    /** Returns the samples at this node. Immutable. */
    public List<Sample> getSamples() {
        return samples;
    }

    /** Returns the child nodes, indexed by path component. Immutable. */
    public Map<String, SampleTree> getChildren() {
        return children;
    }

    // -------------------------------------------------------------------------
    // Computed properties
    // -------------------------------------------------------------------------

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

    /** Returns the most recent sample at the top node, or null if none. */
    public Sample current() {
        if (samples.isEmpty()) {
            return null;
        }
        return samples.get(samples.size() - 1);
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

    // -------------------------------------------------------------------------
    // Utility methods (optional)
    // -------------------------------------------------------------------------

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
        return "Tree(" + samples.size() + " samples, " + children.size() + " children)";
    }
}
