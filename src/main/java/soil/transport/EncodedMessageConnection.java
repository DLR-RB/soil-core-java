package soil.transport;

import java.util.concurrent.CompletableFuture;

/**
 * A connection to a component that transmits and receives encoded messages.
 */
public interface EncodedMessageConnection {

    /**
     * Send a message to the component via the underlying transport layer.
     *
     * @param message The message to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the message was transmitted.
     */
    CompletableFuture<Void> send(byte[] message);

    /**
     * Set the receiver for encoded messages from this connection.
     *
     * @param receiver The receiver of the encoded messages coming in over this connection
     * @return A CompletableFuture that completes when the receiver has been set
     */
    void setReceiver(EncodedMessageReceiver receiver);

    /**
     * Convert this connection to a message connection using the provided encoding.
     *
     * @param encoding The encoding to use for messages over the connection
     * @return A CompletableFuture that completes with the message-based connection
     */
    default MessageConnection apply(MessageEncoding encoding) {
        return new DecodedConnection(this, encoding);
    }
}
