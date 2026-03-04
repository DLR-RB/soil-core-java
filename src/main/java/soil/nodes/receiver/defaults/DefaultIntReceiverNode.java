package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.nodes.receiver.typed.IntReceiverNode;
import soil.primitives.Path;

public class DefaultIntReceiverNode extends DefaultReceiverNode implements IntReceiverNode {

    public DefaultIntReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
