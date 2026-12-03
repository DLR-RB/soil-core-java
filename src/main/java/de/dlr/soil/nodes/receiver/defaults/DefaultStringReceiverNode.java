package de.dlr.soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.receiver.typed.StringReceiverNode;

/**
 * A node that can receive strings
 */
public class DefaultStringReceiverNode extends DefaultReceiverNode implements StringReceiverNode {

    /**
     * Create a node that can receive strings
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultStringReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
