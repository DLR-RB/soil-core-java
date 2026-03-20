package soil.transport;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Message;

/**
 * A type that can receive messages.
 *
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
     *
     * Note:
     * Processing may involve long-running work such as:
     * - Network forwarding
     * - Storage access
     * - Subscription matching
     * - Data decoding
     */
    @NotNull CompletableFuture<Void> didReceive(@NotNull Message message);
}
