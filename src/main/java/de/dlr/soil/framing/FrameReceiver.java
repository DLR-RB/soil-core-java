package de.dlr.soil.framing;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

/**
 * A type that can receive messages.
 */
public interface FrameReceiver {

    /**
     * Process a received message.
     * <br>
     * Each call to this function contains exactly the bytes of one frame.
     *
     * @param data The frame to process
     * @return A CompletableFuture representing the asynchronous processing of the message
     */
    @NotNull CompletableFuture<Void> accept(byte @NotNull [] data);
}