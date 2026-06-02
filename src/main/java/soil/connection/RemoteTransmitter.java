package soil.connection;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;

/**
 * Process data from a remote component that transmits data
 */
public final class RemoteTransmitter implements Receiver {

    /**
     * The connection to receive messages
     */
    private final MessageConnection connection;

    /**
     * The object managing active message batches
     */
    private final RemoteDataCollector batches;

    /**
     * Create an interface to a remote transmitter.
     *
     * @param receiver       the receiver to get data from the remote
     * @param connection     the connection to the component via transport layer
     * @param batchTimeout   timeout in seconds for incoming batches
     */
    public RemoteTransmitter(
        Receiver receiver,
        MessageConnection connection,
        double batchTimeout
    ) {
        this.connection = connection;
        this.batches = new RemoteDataCollector(receiver, batchTimeout);

        // Register to receive messages from the component
        connection.setReceiver(batches);
    }

    /**
     * Create an interface to a remote transmitter with the default timeout of 30 seconds.
     *
     * @param receiver       the receiver to get data from the remote
     * @param connection     the connection to the component via transport layer
     */
    public RemoteTransmitter(Receiver receiver, MessageConnection connection) {
        this(receiver, connection, 30);
    }

    /**
     * Set the receiver for data received over the connection.
     */
    public void setReceiver(Receiver receiver) {
        batches.setReceiver(receiver);
    }

    /**
     * Get the receiver of incoming messages.
     */
    public Receiver getReceiver() {
        return batches.getReceiver();
    }

    /**
     * Accessor for the underlying connection (optional utility).
     */
    public MessageConnection getConnection() {
        return connection;
    }

    // MARK: Receiver

    /**
     * Send data to the remote over the underlying connection
     */
    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return connection.receive(tree, path);
    }
}
