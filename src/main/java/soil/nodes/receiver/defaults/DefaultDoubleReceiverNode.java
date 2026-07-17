package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.DoubleReceiverNode;

public class DefaultDoubleReceiverNode extends DefaultReceiverNode implements DoubleReceiverNode {

    public DefaultDoubleReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
