package de.dlr.soil.nodes.storage.defaults;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.storage.typed.DoubleStorageNode;

/**
 * A node in a tree that is expected to contain doubles as the value.
 */
public class DefaultDoubleStorageNode extends DefaultStorageNode implements DoubleStorageNode {

    /**
     * Create a node that contains doubles
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultDoubleStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
