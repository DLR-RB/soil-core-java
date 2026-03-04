package soil.nodes.storage.typed;

import soil.nodes.provider.typed.IntProviderNode;
import soil.nodes.receiver.typed.IntReceiverNode;
import soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain integers as the value.
 */
public interface IntStorageNode extends IntProviderNode, IntReceiverNode, StorageNode {

}
