package soil.primitives;

import java.util.*;

/**
 * A tree structure that allows mutation of samples and child nodes.
 * <p>
 * MutableSampleTree mirrors Swift's MutableSampleTree:
 * - Each node stores a mutable list of samples.
 * - Each node stores a mutable map of child nodes indexed by path components.
 * </p>
 */
public final class MutableSampleTree {

    /** The samples at this tree node (mutable). */
    private final List<Sample> samples;

    /** The child nodes of the tree, indexed by path component (mutable). */
    private final Map<String, MutableSampleTree> children;

    // -------------------------------------------------------------------------
    // Constructors
    // -------------------------------------------------------------------------

    /**
     * Create a tree with given samples and child nodes.
     *
     * @param samples the list of samples at this node
     * @param children the map of child nodes
     */
    public MutableSampleTree(List<Sample> samples, Map<String, MutableSampleTree> children) {
        this.samples = new ArrayList<>(Objects.requireNonNull(samples));
        this.children = new HashMap<>(Objects.requireNonNull(children));
    }

    /**
     * Create an empty tree (no samples, no children).
     */
    public MutableSampleTree() {
        this.samples = new ArrayList<>();
        this.children = new HashMap<>();
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    /** Returns the mutable list of samples at this node. */
    public List<Sample> getSamples() {
        return samples;
    }

    /** Returns the mutable map of child nodes. */
    public Map<String, MutableSampleTree> getChildren() {
        return children;
    }

    // -------------------------------------------------------------------------
    // Conversion to immutable tree
    // -------------------------------------------------------------------------

    /**
     * Converts this mutable tree to an immutable SampleTree.
     *
     * @return a new SampleTree containing the same samples and child nodes
     */
    public SampleTree toImmutable() {
        Map<String, SampleTree> immutableChildren = new HashMap<>();
        for (Map.Entry<String, MutableSampleTree> entry : children.entrySet()) {
            immutableChildren.put(entry.getKey(), entry.getValue().toImmutable());
        }
        return new SampleTree(samples, immutableChildren);
    }

    // -------------------------------------------------------------------------
    // Mutation methods
    // -------------------------------------------------------------------------

    /**
     * Inserts samples into the tree at the given path.
     * <p>
     * If the path does not exist, intermediate nodes are created.
     * The new samples are appended to any existing samples.
     * </p>
     *
     * @param samplesToAdd the samples to add
     * @param path the path where the samples should be inserted
     */
    public void insert(List<Sample> samplesToAdd, Path path) {
        MutableSampleTree node = findOrCreateNode(path);
        node.samples.addAll(samplesToAdd);
    }

    /**
     * Helper method to navigate or create nodes along a path.
     *
     * @param path the path to navigate
     * @return the MutableSampleTree node at the end of the path
     */
    private MutableSampleTree findOrCreateNode(Path path) {
        MutableSampleTree current = this;
        for (String component : path.getComponents()) {
            current = current.children.computeIfAbsent(component, k -> new MutableSampleTree());
        }
        return current;
    }

    // -------------------------------------------------------------------------
    // Optional convenience methods
    // -------------------------------------------------------------------------

    /**
     * Checks whether the tree (including children) contains any samples.
     *
     * @return true if empty, false otherwise
     */
    public boolean isEmpty() {
        if (!samples.isEmpty()) {
            return false;
        }
        for (MutableSampleTree child : children.values()) {
            if (!child.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return "MutableTree(" +
                samples.size() +
                " samples, " + children.size() +
                " children)";
    }
}
