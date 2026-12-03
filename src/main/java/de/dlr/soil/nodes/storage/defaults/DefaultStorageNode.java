package de.dlr.soil.nodes.storage.defaults;

import org.jetbrains.annotations.NotNull;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.storage.StorageNode;
import de.dlr.soil.nodes.tree.DefaultTreeNode;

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
