package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.StorageNode;
import soil.nodes.tree.DefaultTreeNode;


public class DefaultStorageNode extends DefaultTreeNode implements StorageNode {

    private final Storage storage;

    public DefaultStorageNode(Storage storage, Path path) {
        super(path);
        this.storage = storage;
    }

    public Storage storage() {
        return storage;
    }
}
