package soil.nodes.storage.defaults;

import soil.primitives.Path;
import soil.components.Storage;
import soil.nodes.storage.typed.IntStorageNode;

/**
 * A node in a tree that is expected to contain integers as the value.
 */
public class DefaultIntStorageNode extends DefaultStorageNode implements IntStorageNode {

    public DefaultIntStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
