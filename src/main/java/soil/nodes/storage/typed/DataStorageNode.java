package soil.nodes.storage.typed;

import soil.nodes.provider.typed.DataProviderNode;
import soil.nodes.receiver.typed.DataReceiverNode;
import soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain data as the value.
 */
public interface DataStorageNode extends DataProviderNode, DataReceiverNode, StorageNode {

}
