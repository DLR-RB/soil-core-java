package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.typed.StringStorageNode;

public class DefaultStringStorageNode extends DefaultStorageNode implements StringStorageNode {

    public DefaultStringStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
