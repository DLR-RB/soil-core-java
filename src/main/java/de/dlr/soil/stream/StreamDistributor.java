package de.dlr.soil.stream;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A type that transmits stream data to a receiver.
 */
public interface StreamDistributor {

    /**
     * Set the receiver for encoded data from this connection.
     *
     * @param receiver The receiver of the data coming in over this connection
     * @return A future to wait for completion
     */
    @NotNull CompletableFuture<Void> setReceiver(@Nullable StreamReceiver receiver);

    /**
     * Get the current receiver of stream bytes.
     * @return The current receiver
     */
    @NotNull CompletableFuture<@Nullable StreamReceiver> getReceiver();
}
