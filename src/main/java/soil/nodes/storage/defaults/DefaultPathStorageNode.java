package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.data.Path;
import soil.nodes.storage.typed.PathStorageNode;

public class DefaultPathStorageNode extends DefaultStorageNode implements PathStorageNode {

    public DefaultPathStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
