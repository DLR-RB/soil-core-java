package de.dlr.soil.nodes.storage.typed;

import de.dlr.soil.nodes.provider.typed.DataProviderNode;
import de.dlr.soil.nodes.receiver.typed.DataReceiverNode;
import de.dlr.soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain data as the value.
 */
public interface DataStorageNode extends DataProviderNode, DataReceiverNode, StorageNode {

}
