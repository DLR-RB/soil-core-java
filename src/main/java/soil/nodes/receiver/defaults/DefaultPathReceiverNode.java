package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.PathReceiverNode;

/**
 * A node that can receive paths
 */
public class DefaultPathReceiverNode extends DefaultReceiverNode implements PathReceiverNode {

    /**
     * Create a node that can receive paths
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultPathReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
