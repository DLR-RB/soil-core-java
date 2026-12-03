package de.dlr.soil.nodes.storage.typed;

import de.dlr.soil.nodes.provider.typed.StringProviderNode;
import de.dlr.soil.nodes.receiver.typed.StringReceiverNode;
import de.dlr.soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain strings as the value.
 */
public interface StringStorageNode extends StringProviderNode, StringReceiverNode, StorageNode {

}
