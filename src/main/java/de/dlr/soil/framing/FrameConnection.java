package de.dlr.soil.framing;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Connection;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.log.Logger;
import de.dlr.soil.messaging.DecodedConnection;
import de.dlr.soil.messaging.MessageConnection;

/**
 * A connection to a component that transmits and receives frames.
 */
public interface FrameConnection extends Connection, FrameDistributor {

    /**
     * Send a message to the component via the underlying transport layer.
     *
     * @param message The message to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the message was transmitted.
     */
    @NotNull CompletableFuture<Void> send(byte @NotNull [] message);


    /**
     * Convert this connection to a message connection using the provided encoding.
     *
     * @param encoding The encoding to use for messages over the connection
     * @return A CompletableFuture that completes with the message-based connection
     */
    default @NotNull MessageConnection apply(@NotNull MessageEncoding encoding) {
        return new DecodedConnection(this, encoding);
    }

    /**
     * Convert this connection to a message connection using the provided encoding.
     *
     * @param encoding The encoding to use for messages over the connection
     * @param logger The logger to use for internal encoding errors
     * @return A CompletableFuture that completes with the message-based connection
     */
    default @NotNull MessageConnection apply(@NotNull MessageEncoding encoding, @Nullable Logger logger) {
        return new DecodedConnection(this, encoding, logger);
    }
}
