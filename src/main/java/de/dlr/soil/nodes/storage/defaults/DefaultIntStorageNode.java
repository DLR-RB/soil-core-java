package de.dlr.soil.nodes.storage.defaults;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.storage.typed.IntStorageNode;

/**
 * A node in a tree that is expected to contain integers as the value.
 */
public class DefaultIntStorageNode extends DefaultStorageNode implements IntStorageNode {

    /**
     * Create a node that contains integers
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultIntStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
