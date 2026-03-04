package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.nodes.receiver.ReceiverNode;
import soil.nodes.tree.DefaultTreeNode;
import soil.primitives.Path;

public class DefaultReceiverNode extends DefaultTreeNode implements ReceiverNode {

    private final Receiver receiver;

    public DefaultReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(path);
        this.receiver = receiver;
    }

    @Override
    public Receiver receiver() {
        return receiver;
    }
}
