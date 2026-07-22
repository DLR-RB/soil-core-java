package soil.nodes.tree;

import org.jetbrains.annotations.NotNull;

import soil.data.Path;

/**
 * A node in a tree.
 */
public class DefaultTreeNode implements TreeNode {

    private final Path path;

    /**
     * Create a node in a tree.
     * @param path The path of the node
     */
    public DefaultTreeNode(@NotNull Path path) {
        this.path = path;
    }

    @Override
    public Path path() {
        return path;
    }
}
