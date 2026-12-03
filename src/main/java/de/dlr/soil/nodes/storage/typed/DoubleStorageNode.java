package de.dlr.soil.nodes.storage.typed;

import de.dlr.soil.nodes.provider.typed.DoubleProviderNode;
import de.dlr.soil.nodes.receiver.typed.DoubleReceiverNode;
import de.dlr.soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain doubles as the value.
 */
public interface DoubleStorageNode extends DoubleProviderNode, DoubleReceiverNode, StorageNode {

}
