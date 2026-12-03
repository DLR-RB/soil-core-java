package de.dlr.soil.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * A generic tree that can store some value at each node.
 * @param <T> The type of the value that each tree node can store
 * @param <Self> A reference to concrete subclasses, using Curiously Recurring Generic Pattern (CRGP)
 */
public abstract class BaseTree<T, Self extends BaseTree<T, Self>> {

    /** The value at the root */
    public @Nullable T value;

    /** The child trees, indexed by name */
    public final @NotNull Map<String, Self> children;

    /**
     * Constructor for a new tree
     * @param value The value at the root
     * @param children The child nodes of the root
     */
    protected BaseTree(@Nullable T value, @NotNull Map<String, Self> children) {
        this.value = value;
        this.children = Names.normalizeKeys(children);
    }

    // MARK: Subclass requirements

    /**
     * Abstract function implemented by subclasses as a type-safe way to get `this` as the `Self` type.
     * @return `this` as `Self`
     */
    protected abstract @NotNull Self self();

    /**
     * Create a new instance of a tree, implemented by subclasses.
     * This function is needed because it's not possible to construct a tree using `new Self()` here.
     * In most cases this will just be a constructor call.
     * @param value The value at the root of the tree
     * @param children The children of the root node
     * @return A tree with the value and children
     */
    protected abstract @NotNull Self create(@Nullable T value, @NotNull Map<String, Self> children);

    /**
     * Query a subclass if a value is deemed `empty` for calls to `isEmpty()`
     * @param value The value to check
     * @return true, if the value is considered empty (e.g. an empty list)
     */
    protected abstract boolean valueIsEmpty(@NotNull T value);

    /**
     * Merge a value with the current value at this node.
     * @param value The new value to merge into this node
     * @return The new value at this node
     */
    protected abstract @NotNull T mergeValue(@NotNull T value);

    /**
     * Describe a value as a string, implemented by subclasses
     * @param value The value to describe
     * @return A concise string describing the value
     */
    protected abstract @NotNull String describeValue(@NotNull T value);

    /**
     * Add a comprehensive description to a string builder
     * @param value The value to describe
     * @param builder The builder to which the description should be added
     * @param indent The indent to use for new lines
     */
    protected abstract void addDescription(@NotNull T value, @NotNull StringBuilder builder, @NotNull String indent);

    // MARK: Child operations

    /**
     * Get a child tree, if it exists
     * @param name The name of the child
     * @return The child, or null
     */
    public @Nullable Self getChild(String name) {
        return children.get(Names.normalize(name));
    }

    /**
     * Get an existing child tree, or create it.
     * @param name The name of the child
     * @return The child tree
     */
    public @NotNull Self getOrCreateChild(String name) {
        Self child = getChild(name);
        if  (child != null) {
            return child;
        }
        return createChild(name);
    }

    /**
     * Create a child with a name.
     * An existing child will be replaced.
     * @param name The name of the child
     * @return The created child.
     */
    public @NotNull Self createChild(String name) {
        return createChild(name, null, new HashMap<>());
    }

    /**
     * Create a child with a name.
     * An existing child will be replaced.
     * @param name The name of the child
     * @param value The value for the child node
     * @return The created child.
     */
    public @NotNull Self createChild(String name, @Nullable T value) {
        return createChild(name, value, new HashMap<>());
    }

    /**
     * Create a child.
     * An existing child will be replaced.
     * @param name The name of the child
     * @param children The children of the child to create
     * @return The created child.
     */
    public @NotNull Self createChild(String name, @NotNull Map<String, Self> children) {
        return createChild(name, null, children);
    }

    /**
     * Create a child.
     * An existing child will be replaced.
     * @param name The name of the child
     * @param value The value for the child node
     * @param children The children of the child to create
     * @return The created child.
     */
    public @NotNull Self createChild(String name, @Nullable T value, @NotNull Map<String, Self> children) {
        Self child = create(value, children);
        this.children.put(Names.normalize(name), child);
        return child;
    }

    // MARK: Content

    /**
     * Indicate if the tree contains any values that are considered non-empty
     * @return true, if the tree contains no values
     */
    public boolean isEmpty() {
        if (value != null && !valueIsEmpty(value)) {
            return false;
        }
        for (Self child : children.values()) {
            if (!child.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Indicate if the tree has any child trees attached
     * @return true, if there is at least one child tree
     */
    public boolean hasChildren() {
        return !children.isEmpty();
    }

    /**
     * Indicate if the root contains a value
     * @return true, if the root contains null or a value that is treated as empty.
     */
    public boolean hasEmptyValue() {
        if (value == null) {
            return true;
        }
        return valueIsEmpty(value);
    }

    /**
     * Count the number of non-empty values in the tree
     * @return The number of nodes with a non-empty value
     */
    public int numberOfValues() {
        int result = hasEmptyValue() ? 0 : 1;
        for (Self child : children.values()) {
            result += child.numberOfValues();
        }
        return result;
    }
    // MARK: Path operations

    /**
     * Add a value at a path
     * @param value The value to set for the path, possibly replacing an existing value
     * @param path The path where the value should be inserted
     */
    public void setValueAtPath(@Nullable T value, Path path) {
        getOrCreateTree(path).value = value;
    }

    /**
     * Get an existing node for a path
     * @param path The path of interest
     * @return The tree at the path, or null
     */
    public @Nullable Self existingTree(Path path) {
        @NotNull Self current = self();
        for (String component : path.getComponents()) {
            @Nullable Self child = current.getChild(component);
            if (child == null) {
                return null;
            }
            current = child;
        }
        return current;
    }

    /**
     * Create a tree along a path, if it doesn't exist
     * @param path The path into the tree
     * @return The tree at the specified path
     */
    public @NotNull Self getOrCreateTree(Path path) {
        @NotNull Self current = self();
        for (String component : path.getComponents()) {
            current = current.getOrCreateChild(component);
        }
        return current;
    }

    /**
     * Compute the path of the first node in the tree that has samples or more than one child,
     * and return this path and the subtree at this node.
     *
     * @return The path and tree of the contained tree
     */
    public @NotNull SubTree<Self> containedTree() {
        List<String> path = new ArrayList<>();
        @NotNull Self current = self();
        // If there are samples, then we need to directly return the tree
        // If there is more than one child, or no children, the return the entire tree, which may contain samples
        while (current.hasEmptyValue() && current.children.size() == 1) {
            Map.Entry<String, Self> entry = current.children.entrySet().iterator().next();
            current = entry.getValue();
            path.add(entry.getKey());
        }
        return new SubTree<>(new Path(path), current);
    }

    /**
     * Get the list of nodes along a path, as far as they exist.
     * @param path The path for which the nodes should be found
     * @return The list of nodes matching the path, including the root node
     */
    public @NotNull List<Self> existingNodesAlongPath(Path path) {
        Self current = self();
        List<Self> nodes = new ArrayList<>(path.size() + 1);
        nodes.add(current);
        for (String component : path.getComponents()) {
            current = current.getChild(component);
            if (current == null) {
                break;
            }
            nodes.add(current);
        }
        return nodes;
    }

    /**
     * Get the list of nodes along a path, as far as they exist.
     * @param path The path for which the nodes should be found
     * @return The list of nodes matching the path, including the root node
     */
    public @NotNull List<Self> nodesAlongPath(Path path) {
        Self current = self();
        List<Self> nodes = new ArrayList<>(path.size() + 1);
        nodes.add(current);
        for (String component : path.getComponents()) {
            current = current.getOrCreateChild(component);
            nodes.add(current);
        }
        return nodes;
    }

    // MARK: Merge

    /**
     * Merge a value with the current value at the root
     * @param value The value to merge
     */
    public void merge(@NotNull T value) {
        this.value = mergeValue(value);
    }

    /**
     * Insert a tree into this tree at a specific path
     *
     * @param tree The tree to add
     * @param path The path within this tree where the tree is added.
     */
    public void merge(Self tree, Path path) {
        getOrCreateTree(path).merge(tree);
    }

    /**
     * Insert a tree into this tree.
     * Values are merged according to the mergeValue() function.
     * @param tree The tree to merge into the current tree
     */
    public void merge(@NotNull Self tree) {
        if (tree.value != null) {
            merge(tree.value);
        }
        for (Map.Entry<String, Self> child : tree.children.entrySet()) {
            Self node = getOrCreateChild(child.getKey());
            node.merge(child.getValue());
        }
    }

    /**
     * Replace children of this node
     * @param children The list of name-tree pairs to replace
     */
    public void replace(List<NamedTree<Self>> children) {
        for (NamedTree<Self> child : children) {
            Self childTree = child.tree();
            if (childTree.isEmpty()) {
                this.children.remove(Names.normalize(child.name()));
                continue;
            }
            this.children.put(Names.normalize(child.name()), childTree);
        }
    }

    /**
     * Replace a child with a new one.
     * If the child tree is empty, then the child will be removed
     * @param name The name of the child
     * @param child The child to insert
     */
    public void replace(String name, Self child) {
        if (child.isEmpty()) {
            children.remove(Names.normalize(name));
        } else {
            children.put(Names.normalize(name), child);
        }
    }

    // MARK: Reduce

    /**
     * Remove all empty branches from the tree
     */
    public void trim() {
        for (Map.Entry<String, Self> child : children.entrySet()) {
            Self childTree = child.getValue();
            childTree.trim();
            if (childTree.isEmpty()) {
                children.remove(child.getKey());
            }
        }
    }

    // MARK: Standard object functions

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof SampleTree tree)) {
            return false;
        }
        return Objects.equals(value, tree.value) && children.equals(tree.children);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, children);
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
        if (value != null && !valueIsEmpty(value)) {
            result += "value: " + describeValue(value);
        }
        if (children.isEmpty()) {
            return result;
        }
        if (!result.isEmpty()) {
            result += ", ";
        }
        result += children.size() + " children";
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

    void fullContentDescription(StringBuilder builder, String indent) {
        String newIndent = indent + "  ";
        if (value != null && !valueIsEmpty(value)) {
            builder.append(indent);
            builder.append("Value:");
            builder.append(newIndent);
            addDescription(value, builder, newIndent);
        }
        if (!children.isEmpty()) {
            builder.append(indent);
            builder.append(children.size());
            builder.append(" children:\n");
            String childIndent = newIndent + "  ";
            for (Map.Entry<String, Self> entry: children.entrySet()) {
                builder.append(newIndent);
                builder.append(entry.getKey());
                builder.append(":\n");
                entry.getValue().fullContentDescription(builder, childIndent);
            }
        }
    }

    /**
     * Create a copy of the tree
     * @return The copy of the tree
     */
    public Self copy() {
        Map<String, Self> children = new HashMap<>();
        for (Map.Entry<String, Self> entry : this.children.entrySet()) {
            Self child = entry.getValue();
            children.put(entry.getKey(), child.copy());
        }
        return create(value, children);
    }
}
