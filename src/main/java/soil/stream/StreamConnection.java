package soil.stream;

import java.util.concurrent.CompletableFuture;

import soil.transport.EncodedMessageConnection;

/**
 * A connection to a component that transmits and receives encoded messages.
 */
public interface StreamConnection {

    /**
     * Send a message to the component via the underlying transport layer.
     *
     * @param bytes The message to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the message was transmitted.
     */
    CompletableFuture<Void> send(byte[] bytes);

    /**
     * Set the receiver for encoded messages from this connection.
     *
     * @param receiver The receiver of the encoded messages coming in over this connection
     * @return A CompletableFuture that completes when the receiver has been set
     */
    void setReceiver(StreamReceiver receiver);

    /**
     * Convert this stream to an encoded message connection using the provided framing.
     *
     * @param framing The framing to use for encoded messages transmitted over the stream
     * @return A CompletableFuture that completes with the encoded message connection
     */
    default EncodedMessageConnection apply(StreamFraming framing) {
        return new DecodedStream(this, framing);
    }
}
