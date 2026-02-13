package soil.stream;

import java.util.concurrent.CompletableFuture;

import soil.transport.EncodedMessageConnection;

/**
 * A connection to a component that transmits and receives bytes.
 */
public interface StreamConnection {

    /**
     * Send bytes to the component via the underlying transport layer.
     *
     * @param bytes The bytes to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the bytes handled.
     */
    CompletableFuture<Void> send(byte[] bytes);

    /**
     * Set the receiver for encoded data from this connection.
     *
     * @param receiver The receiver of the data coming in over this connection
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
