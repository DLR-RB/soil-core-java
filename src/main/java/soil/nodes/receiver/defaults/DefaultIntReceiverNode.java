package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.IntReceiverNode;

/**
 * A node that can receive integers
 */
public class DefaultIntReceiverNode extends DefaultReceiverNode implements IntReceiverNode {

    /**
     * Create a node that can receive integers
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultIntReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
