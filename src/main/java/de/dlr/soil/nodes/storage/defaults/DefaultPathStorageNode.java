package de.dlr.soil.nodes.storage.defaults;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.storage.typed.PathStorageNode;

/**
 * A node in a tree that is expected to contain paths as the value.
 */
public class DefaultPathStorageNode extends DefaultStorageNode implements PathStorageNode {

    /**
     * Create a node that contains paths
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultPathStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
