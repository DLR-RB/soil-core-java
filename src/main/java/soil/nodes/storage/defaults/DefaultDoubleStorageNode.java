package soil.nodes.storage.defaults;

import soil.primitives.Path;
import soil.components.Storage;
import soil.nodes.storage.typed.DoubleStorageNode;

/**
 * A node in a tree that is expected to contain doubles as the value.
 */
public class DefaultDoubleStorageNode extends DefaultStorageNode implements DoubleStorageNode {

    public DefaultDoubleStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
