package de.dlr.soil.nodes.storage.typed;

import de.dlr.soil.nodes.provider.typed.IntProviderNode;
import de.dlr.soil.nodes.receiver.typed.IntReceiverNode;
import de.dlr.soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain integers as the value.
 */
public interface IntStorageNode extends IntProviderNode, IntReceiverNode, StorageNode {

}
