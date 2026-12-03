package de.dlr.soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.ReceiverNode;

/**
 * A node that can receive doubles
 */
public interface DoubleReceiverNode extends ReceiverNode {

    /**
     * Ingest a new double value with the current timestamp
     * @param value The new value to set
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(double value) {
        return set(Value.of(value));
    }

    /**
     * Ingest a double with a timestamp
     *
     * @param value The double to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(double value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
