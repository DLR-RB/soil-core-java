package soil.connection;

import java.util.concurrent.CompletableFuture;

import soil.components.Receiver;
import soil.primitives.Message;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Process data from a remote component that transmits data.
 */
public class RemoteTransmitter implements MessageReceiver {

    private final Receiver receiver;

    /**
     * Create an interface to a remote transmitter.
     *
     * @param receiver   The receiver to get data from the remote
     * @param connection The connection to the component via a transport layer
     */
    public RemoteTransmitter(Receiver receiver, MessageConnection connection) {
        this.receiver = receiver;

        // Register to receive messages from the component asynchronously
        connection.setReceiver(this);
    }

    // --------------------------
    // MessageReceiver implementation
    // --------------------------
    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        if (!message.hasSamples()) {
            return CompletableFuture.completedFuture(null);
        }

        // Forward samples to the receiver
        return receiver.receive(message.allSamples(), message.path());
    }
}
