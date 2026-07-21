package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.DataReceiverNode;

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
