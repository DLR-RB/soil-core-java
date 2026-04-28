package soil.stream;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.transport.EncodedMessageConnection;
import soil.log.Logger;
import soil.transport.Connection;

/**
 * A connection to a component that transmits and receives bytes.
 */
public interface StreamConnection extends Connection {

    /**
     * Send bytes to the component via the underlying transport layer.
     *
     * @param bytes The bytes to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the bytes handled.
     */
    @NotNull CompletableFuture<Void> send(@NotNull byte[] bytes);

    /**
     * Set the receiver for encoded data from this connection.
     *
     * @param receiver The receiver of the data coming in over this connection
     */
    void setReceiver(@Nullable StreamReceiver receiver);

    /**
     * Convert this stream to an encoded message connection using the provided framing.
     *
     * @param framing The framing to use for encoded messages transmitted over the stream
     * @param logger The logger to use for errors during framing
     * @return A CompletableFuture that completes with the encoded message connection
     */
    default @NotNull EncodedMessageConnection apply(@NotNull StreamFraming framing, Logger logger) {
        return new DecodedStream(this, framing, logger);
    }

    /**
     * Convert this stream to an encoded message connection using the provided framing.
     *
     * @param framing The framing to use for encoded messages transmitted over the stream
     * @return A CompletableFuture that completes with the encoded message connection
     */
    default @NotNull EncodedMessageConnection apply(@NotNull StreamFraming framing) {
        return apply(framing, null);
    }
}
