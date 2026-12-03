package de.dlr.soil.framing;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 A frame distributor represents a component that transmits frames without being prompted
 */
public interface FrameDistributor {

    /**
     * Set the receiver for frames from this connection.
     *
     * @param receiver The receiver of the frames coming in over this connection
     * @return A CompletableFuture that completes when the receiver has been set
     */
    @NotNull CompletableFuture<Void> setReceiver(@Nullable FrameReceiver receiver);

    /**
     * Get the current receiver of frames
     * @return The current receiver
     */
    @NotNull CompletableFuture<@Nullable FrameReceiver> getReceiver();
}
