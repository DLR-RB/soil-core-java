package soil.nodes.storage.defaults;

import soil.components.Storage;
import soil.nodes.storage.typed.PathStorageNode;
import soil.primitives.Path;

public class DefaultPathStorageNode extends DefaultStorageNode implements PathStorageNode {

    public DefaultPathStorageNode(Storage storage, Path path) {
        super(storage, path);
    }
}
