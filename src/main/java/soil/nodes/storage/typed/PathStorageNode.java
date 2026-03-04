package soil.nodes.storage.typed;

import soil.nodes.provider.typed.PathProviderNode;
import soil.nodes.receiver.typed.PathReceiverNode;
import soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain paths as the value.
 */
public interface PathStorageNode extends PathProviderNode, PathReceiverNode, StorageNode {

}
