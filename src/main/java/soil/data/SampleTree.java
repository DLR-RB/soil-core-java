package soil.data;

import java.time.Instant;
import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tree structure containing timestamped values (samples).
 * <p>
 * Each node stores a list of samples and a map of child nodes indexed by path component.
 * </p>
 * @param samples The samples of the root node
 * @param children The child nodes of the root node
 */
public record SampleTree(
        @NotNull List<Sample> samples,
        @NotNull Map<String, SampleTree> children
) {
    // MARK: Constructors

    /**
     * Create a tree with given samples and child nodes.
     *
     * @param samples the list of samples at the root node
     * @param children the map of child nodes by path component
     */
    public SampleTree {

    }

    /**
     * Create a tree with given samples.
     *
     * @param samples the list of samples at the root node
     */
    public SampleTree(@NotNull List<Sample> samples) {
        this(samples, Map.of());
    }

    /**
     * Create an empty tree (no samples, no children).
     */
    public SampleTree() {
        this(List.of(), Map.of());
    }

    /**
     * Create a tree with a value at the root and optional timestamp and children.
     *
     * @param value the Value at the root
     * @param timestamp the optional timestamp
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Value value, @Nullable Instant timestamp, @NotNull Map<String, SampleTree> children) {
        this(List.of(new Sample(value, timestamp)), children);
    }

    /**
     * Create a tree with a value at the root and optional timestamp.
     *
     * @param value the value at the root
     * @param time the optional timestamp
     */
    public SampleTree(@NotNull Value value, @Nullable Instant time) {
        this(List.of(new Sample(value, time)));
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
     * Create a tree with a sample at the root.
     *
     * @param sample the sample at the root
     * @param children child nodes of this tree
     */
    public SampleTree(@NotNull Sample sample, @NotNull Map<String, SampleTree> children) {
        this(List.of(sample)/* Prevents null */, children);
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
     * Create a tree with children.
     *
     * @param children The children of the tree
     */
    public SampleTree(@NotNull Map<String, SampleTree> children) {
        this(List.of(), children);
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

    /**
     * Returns an empty tree (no samples, no children).
     * @return An empty tree
     */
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

    /**
     * The most recent sample at the top node of this tree
     * - Note: If the samples contain future values, then those will be returned as well
     * @return The most recent sample
     */
    public @Nullable Sample newestSample() {
        return samples.stream().max(Comparator.naturalOrder()).orElse(null);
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
        for (Sample sample : samples) {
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
     * Compute the path of the first node in the tree that has samples or more than one child,
     * and return this path and the subtree at this node.
     * @return The tree and path that compose this tree
     */
    public @NotNull SubTree containedTree() {
        Path path = Path.empty();
        SampleTree current = this;
        // If there are samples, then we need to directly return the tree
        // If there is more than one child, or no children, the return the entire tree, which may contain samples
        while (current.samples.isEmpty() && current.children.size() == 1) {
            Map.Entry<String, SampleTree> entry = current.children.entrySet().iterator().next();
            current = entry.getValue();
            path = path.appending(entry.getKey());
        }
        return new SubTree(path, current);
    }

    // MARK: Standard Interfaces

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof SampleTree(List<Sample> otherSamples, Map<String, SampleTree> otherChildren))) {
            return false;
        }
        return samples.equals(otherSamples) && children.equals(otherChildren);
    }

    @Override
    public int hashCode() {
        return Objects.hash(samples, children);
    }

    @Override
    public @NotNull String toString() {
        return "Tree(" + contentDescription() + ")";
    }

    /**
     * Describe the tree briefly
     * @return A string with the number of samples and children
     */
    public String contentDescription() {
        String result = "";
        if (!samples.isEmpty()) {
            result += samples.size() + " samples";
        }
        if (!children.isEmpty()) {
            if (!result.isEmpty()) {
                result += ", ";
            }
            result += children.size() + " children";
        }
        return result;
    }

    /**
     * Create a full description of the tree contents
     * @return A string describing the tree
     */
    public String fullContentDescription() {
        StringBuilder builder = new StringBuilder();
        builder.append("Tree:\n");
        fullContentDescription(builder, "");
        return builder.toString();
    }

    private void fullContentDescription(StringBuilder builder, String indent) {
        String newIndent = indent + "  ";
        if (!samples.isEmpty()) {
            builder.append(indent);
            builder.append(samples.size());
            builder.append(" samples:\n");
            for (Sample sample: samples) {
                builder.append(newIndent);
                builder.append(sample.toString());
                builder.append("\n");
            }
        }
        if (!children.isEmpty()) {
            builder.append(indent);
            builder.append(children.size());
            builder.append(" children:\n");
            String childIndent = newIndent + "  ";
            for (Map.Entry<String, SampleTree> entry: children.entrySet()) {
                builder.append(newIndent);
                builder.append(entry.getKey());
                builder.append(":\n");
                entry.getValue().fullContentDescription(builder, childIndent);
            }
        }
    }
}
