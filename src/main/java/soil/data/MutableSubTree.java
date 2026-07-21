package soil.data;

/**
 * A mutable tree located at a path.
 * @param path The path where the tree is located in another tree
 * @param tree The data at the path
 */
public record MutableSubTree(Path path, MutableSampleTree tree) {

}