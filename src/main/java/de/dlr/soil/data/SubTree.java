package de.dlr.soil.data;

/**
 * A tree located at a path.
 * @param path The path where the tree is located in another tree
 * @param tree The data at the path
 * @param <T> The type of tree contained in the subtree
 */
public record SubTree<T>(Path path, T tree) {

}