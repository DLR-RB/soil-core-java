package de.dlr.soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.ReceiverNode;

/**
 * A node that can receive integers
 */
public interface IntReceiverNode extends ReceiverNode {

    /**
     * Ingest a new integer value with the current timestamp
     * @param value The new value to set
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(long value) {
        return set(Value.of(value));
    }

    /**
     * Ingest an integer with a timestamp
     *
     * @param value The integer to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(long value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
