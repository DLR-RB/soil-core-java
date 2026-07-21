package soil.data;

/**
 * A tree located at a path.
 * @param path The path where the tree is located in another tree
 * @param tree The data at the path
 */
public record SubTree(Path path, SampleTree tree) {

}