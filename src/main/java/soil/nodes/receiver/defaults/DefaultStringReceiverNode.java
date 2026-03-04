package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.nodes.receiver.typed.StringReceiverNode;
import soil.primitives.Path;

public class DefaultStringReceiverNode extends DefaultReceiverNode implements StringReceiverNode {

    public DefaultStringReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
