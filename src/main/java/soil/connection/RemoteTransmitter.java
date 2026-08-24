package soil.connection;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Distributor;
import soil.components.Receiver;
import soil.data.Path;
import soil.data.SampleTree;
import soil.messaging.MessageConnection;

/**
 * Process data from a remote component that transmits data
 */
public final class RemoteTransmitter implements Receiver, Distributor {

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
        connection.setReceiver(batches).join();
    }

    /**
     * Shut down the transmitter, releasing actor resources.
     * Call this function before releasing the object.
     */
    public void shutdown() {
        batches.shutdown();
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
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(Receiver receiver) {
        return batches.setReceiver(receiver);
    }

    /**
     * Get the receiver of incoming messages.
     */
    public  @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return batches.getReceiver();
    }

    /**
     * Get the underlying connection.
     * @return The underlying connection
     */
    public MessageConnection getConnection() {
        return connection;
    }

    // MARK: Receiver

    /**
     * Send data to the remote over the underlying connection
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return connection.accept(tree, path);
    }
}
