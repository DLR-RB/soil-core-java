package de.dlr.soil.nodes.storage.defaults;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.storage.typed.StringStorageNode;

/**
 * A node in a tree that is expected to contain strings as the value.
 */
public class DefaultStringStorageNode extends DefaultStorageNode implements StringStorageNode {

    /**
     * Create a node that contains strings
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultStringStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
