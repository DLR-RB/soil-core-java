package soil.nodes.receiver.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.data.Path;
import soil.nodes.receiver.typed.PathReceiverNode;

public class DefaultPathReceiverNode extends DefaultReceiverNode implements PathReceiverNode {

    public DefaultPathReceiverNode(@NotNull Receiver receiver, @NotNull Path path) {
        super(receiver, path);
    }
}
