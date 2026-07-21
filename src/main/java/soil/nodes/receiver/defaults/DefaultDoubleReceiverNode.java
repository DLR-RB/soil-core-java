package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.DoubleReceiverNode;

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
