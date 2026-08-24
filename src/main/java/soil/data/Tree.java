package soil.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A generic tree that can store some value at each node.
 * @param <T> The type of the value that each tree node can store
 */
public class Tree<T> {

    /** The value at the root */
    public @Nullable T value;

    /** The child trees, indexed by name */
    public @NotNull Map<String, Tree<T>> children;

    /**
     * Create a new tree
     */
    public Tree() {
        this(null);
    }

    /**
     * Create a new tree
     * @param value The value at the root.
     */
    public Tree(@Nullable T value) {
        this(value, new HashMap<>());
    }

    /**
     * Create a new tree.
     * @param value The value at the root
     * @param children The child trees
     */
    public Tree(@Nullable T value, @NotNull Map<String, Tree<T>> children) {
        this.value = value;
        this.children = children;
    }

    /**
     * Get a child tree, if it exists
     * @param name The name of the child
     * @return The child, or null
     */
    public @Nullable Tree<T> getChild(String name) {
        return children.get(name);
    }

    /**
     * Get an existing child tree, or create it.
     * @param name The name of the child
     * @return The child tree
     */
    public @NotNull Tree<T> getOrCreateChild(String name) {
        Tree<T> child = getChild(name);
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
    public @NotNull Tree<T> createChild(String name) {
        Tree<T> child = new Tree<T>();
        children.put(name, child);
        return child;
    }

    /**
     * Indicate if the tree has any child trees attached
     * @return true, if there is at least one child tree
     */
    public boolean hasChildren() {
        return !children.isEmpty();
    }

    /**
     * Get an existing node for a path
     * @param path The path of interest
     * @return The tree at the path, or null
     */
    public @Nullable Tree<T> existingTree(Path path) {
        @NotNull Tree<T> current = this;
        for (String component : path.getComponents()) {
            @Nullable Tree<T> child = current.getChild(component);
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
    public @NotNull Tree<T> getOrCreateTree(Path path) {
        @NotNull Tree<T> current = this;
        for (String component : path.getComponents()) {
            current = current.getOrCreateChild(component);
        }
        return current;
    }
}
