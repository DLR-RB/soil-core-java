package de.dlr.soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.receiver.typed.DataReceiverNode;

/**
 * A node that can receive data
 */
public class DefaultDataReceiverNode extends DefaultReceiverNode implements DataReceiverNode {

    /**
     * Create a node that can receive data
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultDataReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
