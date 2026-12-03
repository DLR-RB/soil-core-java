package de.dlr.soil.stream;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Connection;
import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.StreamFraming;
import de.dlr.soil.log.Logger;

/**
 * A connection to a component that transmits and receives bytes.
 */
public interface StreamConnection extends Connection, StreamDistributor {

    /**
     * Send bytes to the component via the underlying transport layer.
     *
     * @param bytes The bytes to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the bytes handled.
     */
    @NotNull CompletableFuture<Void> send(byte @NotNull [] bytes);

    /**
     * Convert this stream to a frame connection using the provided framing.
     *
     * @param framing The framing to use for messages transmitted over the stream
     * @param logger The logger to use for errors during framing
     * @return A CompletableFuture that completes with the frame connection
     */
    default @NotNull FrameConnection apply(@NotNull StreamFraming framing, Logger logger) {
        return new DecodedStream(this, framing, logger);
    }

    /**
     * Convert this stream to a frame connection using the provided framing.
     *
     * @param framing The framing to use for messages transmitted over the stream
     * @return A CompletableFuture that completes with the frame connection
     */
    default @NotNull FrameConnection apply(@NotNull StreamFraming framing) {
        return apply(framing, null);
    }
}
