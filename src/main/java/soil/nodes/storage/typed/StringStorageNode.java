package soil.nodes.storage.typed;

import soil.nodes.provider.typed.StringProviderNode;
import soil.nodes.receiver.typed.StringReceiverNode;
import soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain strings as the value.
 */
public interface StringStorageNode extends StringProviderNode, StringReceiverNode, StorageNode {

}
