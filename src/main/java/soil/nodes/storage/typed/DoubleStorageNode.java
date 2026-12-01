package soil.nodes.storage.typed;

import soil.nodes.provider.typed.DoubleProviderNode;
import soil.nodes.receiver.typed.DoubleReceiverNode;
import soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain doubles as the value.
 */
public interface DoubleStorageNode extends DoubleProviderNode, DoubleReceiverNode, StorageNode {

}
