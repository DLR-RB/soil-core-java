package soil.nodes.storage.defaults;

import org.jetbrains.annotations.NotNull;
import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.StorageNode;
import soil.nodes.tree.DefaultTreeNode;

/**
 * A node that contains values.
 */
public class DefaultStorageNode extends DefaultTreeNode implements StorageNode {

    private final @NotNull Storage storage;

    /**
     * Create a node that contains values
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultStorageNode(@NotNull Storage storage, @NotNull Path path) {
        super(path);
        this.storage = storage;
    }

    @Override
    public @NotNull Storage storage() {
        return storage;
    }
}
