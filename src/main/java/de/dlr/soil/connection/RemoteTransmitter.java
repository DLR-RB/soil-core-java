package de.dlr.soil.connection;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Distributor;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.MessageConnection;

/**
 * Process data from a remote component that transmits data
 */
public final class RemoteTransmitter implements Receiver, Distributor {

    /**
     * The connection to receive messages
     */
    private final MessageConnection connection;

    /**
     * The object managing active message forwarder
     */
    private final RemoteDataForwarder forwarder;

    /**
     * Create an interface to a remote transmitter.
     *
     * @param receiver       the receiver to get data from the remote
     * @param connection     the connection to the component via transport layer
     */
    public RemoteTransmitter(Receiver receiver, MessageConnection connection) {
        this.connection = connection;
        this.forwarder = new RemoteDataForwarder(receiver);

        // Register to receive messages from the component
        connection.setReceiver(forwarder).join();
    }

    /**
     * Shut down the transmitter, releasing actor resources.
     * Call this function before releasing the object.
     */
    public void shutdown() {
        forwarder.shutdown();
    }

    /**
     * Set the receiver for data received over the connection.
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(Receiver receiver) {
        return forwarder.setReceiver(receiver);
    }

    /**
     * Get the receiver of incoming messages.
     */
    public  @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return forwarder.getReceiver();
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
