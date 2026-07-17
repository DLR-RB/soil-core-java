package soil.data;

/**
 * A mutable tree located at a path.
 */
public record MutableSubTree(Path path, MutableSampleTree tree) {

}