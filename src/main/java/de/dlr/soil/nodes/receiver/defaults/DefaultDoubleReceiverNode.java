package de.dlr.soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.receiver.typed.DoubleReceiverNode;

/**
 * A node that can receive doubles
 */
public class DefaultDoubleReceiverNode extends DefaultReceiverNode implements DoubleReceiverNode {

    /**
     * Create a node that can receive doubles
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultDoubleReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
