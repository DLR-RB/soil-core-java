package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.ReceiverNode;
import soil.nodes.tree.DefaultTreeNode;

/**
 * A node that can receive values
 */
public class DefaultReceiverNode extends DefaultTreeNode implements ReceiverNode {

    private final Receiver receiver;

    /**
     * Create a node that can receive values
     * @param receiver The receiver of the values
     * @param path The path of the node in the tree
     */
    public DefaultReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(path);
        this.receiver = receiver;
    }

    @Override
    public @NotNull Receiver receiver() {
        return receiver;
    }
}
