package de.dlr.soil.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;


/**
 * A generic tree that can store some value at each node.
 * @param <T> The type of the value that each tree node can store
 */
public class Tree<T> extends BaseTree<T, Tree<T>> {

    // MARK: Constructors

    /**
     * Create an empty tree
     */
    public Tree() {
        this(null, new HashMap<>());
    }

    /**
     * Create a tree
     * @param value The value at the root
     */
    public Tree(@Nullable T value) {
        this(value, new HashMap<>());
    }

    /**
     * Create a tree
     * @param children The children of the root node
     */
    public Tree(@NotNull Map<String, Tree<T>> children) {
        super(null, children);
    }

    /**
     * Create a tree
     * @param value The value at the root
     * @param children The children of the root node
     */
    public Tree(@Nullable T value, @NotNull Map<String, Tree<T>> children) {
        super(value, children);
    }

    // MARK: BaseTree implementation

    @Override
    protected @NotNull Tree<T> self() {
        return this;
    }

    /**
     * Create a new tree
     * @param value The value at the root
     * @param children The child trees
     */
    @Override
    protected @NotNull Tree<T> create(@Nullable T value, @NotNull Map<String, Tree<T>> children) {
        return new Tree<>(value, children);
    }

    @Override
    protected boolean valueIsEmpty(@NotNull T value) {
        return false; // All values are considered non-empty
    }

    @Override
    protected @NotNull T mergeValue(@NotNull T value) {
        return value; // Each new value replaces the old one
    }

    @Override
    protected @NotNull String describeValue(@NotNull T value) {
        return value.toString();
    }

    @Override
    protected void addDescription(@NotNull T value, @NotNull StringBuilder builder, @NotNull String indent) {
        builder.append(value.toString());
    }
}
