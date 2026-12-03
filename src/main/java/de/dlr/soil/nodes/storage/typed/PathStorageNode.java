package de.dlr.soil.nodes.storage.typed;

import de.dlr.soil.nodes.provider.typed.PathProviderNode;
import de.dlr.soil.nodes.receiver.typed.PathReceiverNode;
import de.dlr.soil.nodes.storage.StorageNode;

/**
 * A node in a tree that is expected to contain paths as the value.
 */
public interface PathStorageNode extends PathProviderNode, PathReceiverNode, StorageNode {

}
