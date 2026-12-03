package de.dlr.soil.nodes.tree;

import de.dlr.soil.data.Path;

/**
 * A node in a data tree
 */
public interface TreeNode {

    /**
     * Get the path of this node.
     * @return The path of this node.
     * */
    Path path();
}
