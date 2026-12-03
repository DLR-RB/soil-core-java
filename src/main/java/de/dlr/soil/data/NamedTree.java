package de.dlr.soil.data;

import org.jetbrains.annotations.NotNull;

/**
 * A tree with a name, i.e. a single path component
 * @param name The name of the tree
 * @param tree The tree associated with the name
 * @param <T> The type of tree
 */
public record NamedTree<T>(@NotNull String name, @NotNull T tree) { }
