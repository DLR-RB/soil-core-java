package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.nodes.receiver.typed.DataReceiverNode;
import soil.primitives.Path;

public class DefaultDataReceiverNode extends DefaultReceiverNode implements DataReceiverNode {

    public DefaultDataReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
