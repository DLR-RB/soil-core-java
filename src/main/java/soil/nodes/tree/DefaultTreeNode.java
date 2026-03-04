package soil.nodes.tree;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Path;

public class DefaultTreeNode implements TreeNode {

    private final Path path;

    public DefaultTreeNode(@NotNull Path path) {
        this.path = path;
    }

    @Override
    public Path path() {
        return path;
    }
}
