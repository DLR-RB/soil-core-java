package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.nodes.storage.typed.StringStorageNode;
import soil.primitives.Path;

public class DefaultStringStorageNode extends DefaultStorageNode implements StringStorageNode {

    public DefaultStringStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
