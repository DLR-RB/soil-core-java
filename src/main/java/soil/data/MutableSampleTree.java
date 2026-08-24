package soil.data;

import java.util.*;

import org.jetbrains.annotations.NotNull;

/**
 * A tree structure that allows mutation of samples and child nodes.
 * <p>
 * MutableSampleTree mirrors Swift's MutableSampleTree:
 * - Each node stores a mutable list of samples.
 * - Each node stores a mutable map of child nodes indexed by path components.
 * </p>
 *
 * @param samples  The samples at this tree node (mutable).
 * @param children The child nodes of the tree, indexed by path component (mutable).
 */
public record MutableSampleTree(List<Sample> samples, Map<String, MutableSampleTree> children) {

    // MARK: Constructors

    /**
     * Create a tree with given samples and child nodes.
     *
     * @param samples  the list of samples at this node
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
        this(new ArrayList<>(), new HashMap<>());
    }

    // MARK: Accessors

    /**
     * Returns the mutable list of samples at this node.
     *
     * @return The samples at this node
     */
    @Override
    public List<Sample> samples() {
        return samples;
    }

    /**
     * Returns the mutable map of child nodes.
     *
     * @return The child nodes and names of this node
     */
    @Override
    public Map<String, MutableSampleTree> children() {
        return children;
    }

    // MARK: Conversion to immutable tree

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

    // MARK: Mutation methods

    /**
     * Add a sample at the end of the existing samples
     *
     * @param sample The sample to add
     */
    public void append(Sample sample) {
        samples.add(sample);
    }

    /**
     * Add all samples of a list to the existing samples
     *
     * @param samples The list of samples to append.
     */
    public void extend(List<Sample> samples) {
        this.samples.addAll(samples);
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

    /**
     * Create a child with a name
     *
     * @param name The name of the child
     * @return The created child, added to the tree
     */
    public MutableSampleTree createChild(String name) {
        MutableSampleTree child = new MutableSampleTree();
        children.put(name, child);
        return child;
    }

    /**
     * Get an existing child or create it
     *
     * @param name The name of the child
     * @return The child, part of the tree
     */
    public MutableSampleTree getOrCreate(String name) {
        MutableSampleTree child = children.get(name);
        if (child != null) {
            return child;
        }
        return createChild(name);
    }

    /**
     * Insert a tree into this tree.
     *
     * @param tree The tree to add
     * @param path The path within this tree where the tree is added.
     *             The samples are appended to existing samples without sorting.
     */
    public void merge(SampleTree tree, Path path) {
        findOrCreateNode(path).merge(tree);
    }

    /**
     * Insert a tree into this tree.
     *
     * @param tree The tree to add
     *             The samples are appended to existing samples without sorting.
     */
    public void merge(SampleTree tree) {
        samples.addAll(tree.samples());
        for (Map.Entry<String, SampleTree> child : tree.children().entrySet()) {
            MutableSampleTree node = getOrCreate(child.getKey());
            node.merge(child.getValue());
        }
    }

    /**
     * Compute the path of the first node in the tree that has samples or more than one child,
     * and return this path and the subtree at this node.
     *
     * @return The path and tree of the contained tree
     */
    public @NotNull MutableSubTree containedTree() {
        List<String> path = new ArrayList<>();
        MutableSampleTree current = this;
        // If there are samples, then we need to directly return the tree
        // If there is more than one child, or no children, the return the entire tree, which may contain samples
        while (current.samples.isEmpty() && current.children.size() == 1) {
            Map.Entry<String, MutableSampleTree> entry = current.children.entrySet().iterator().next();
            current = entry.getValue();
            path.add(entry.getKey());
        }
        return new MutableSubTree(new Path(path), current);
    }

    // MARK: Standard interfaces and convenience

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
    public @NotNull String toString() {
        return "MutableTree(" +
                samples.size() +
                " samples, " + children.size() +
                " children)";
    }
}
