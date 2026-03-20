package soil.transport;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

/**
 * A type that can receive messages.
 */
public interface EncodedMessageReceiver {

    /**
     * Process a received message.
     *
     * Each call to this function contains exactly the bytes of one encoded message.
     *
     * @param data The encoded message to process
     * @return A CompletableFuture representing the asynchronous processing of the message
     */
    @NotNull CompletableFuture<Void> didReceive(@NotNull byte[] data);
}