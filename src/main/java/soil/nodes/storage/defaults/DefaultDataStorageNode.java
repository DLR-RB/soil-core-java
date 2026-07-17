package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.typed.DataStorageNode;

public class DefaultDataStorageNode extends DefaultStorageNode implements DataStorageNode {

    public DefaultDataStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
