package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.typed.DataStorageNode;

/**
 * A node in a tree that is expected to contain data as the value.
 */
public class DefaultDataStorageNode extends DefaultStorageNode implements DataStorageNode {

    /**
     * Create a node that contains data
     * @param storage The underlying storage to use
     * @param path The path of the node in the tree
     */
    public DefaultDataStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
