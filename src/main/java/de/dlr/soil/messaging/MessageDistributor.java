package de.dlr.soil.messaging;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A message distributor represents a component that transmits messages without being prompted
 */
public interface MessageDistributor {

    /**
     * Set the receiver of the messages
     * @param receiver The receiver of the messages provided by this distributor
     * @return A future that completes when the receiver has been set
     */
    @NotNull CompletableFuture<Void> setReceiver(@Nullable MessageReceiver receiver);

    /**
     * Get the current receiver of the messages
     * @return The future that provides the current receiver
     */
    @NotNull CompletableFuture<@Nullable MessageReceiver> getReceiver();
}
