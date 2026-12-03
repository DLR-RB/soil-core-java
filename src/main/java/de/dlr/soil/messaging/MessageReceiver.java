package de.dlr.soil.messaging;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

/**
 * A type that can receive messages.
 * <br>
 * Implementations process messages that arrive over a MessageConnection
 * or other transport mechanism.
 */
public interface MessageReceiver {

    /**
     * Process a received message.
     *
     * @param message The message to receive.
     * @return A future that completes once the message
     *         has been fully processed.
     * <br>
     * Note:
     * Processing may involve long-running work such as:
     * - Network forwarding
     * - Storage access
     * - Subscription matching
     * - Data decoding
     */
    @NotNull CompletableFuture<Void> accept(@NotNull Message message);
}
