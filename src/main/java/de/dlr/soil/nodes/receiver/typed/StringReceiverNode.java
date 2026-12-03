package de.dlr.soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.ReceiverNode;

/**
 * A node that can receive strings
 */
public interface StringReceiverNode extends ReceiverNode {

    /**
     * Ingest a new string value with the current timestamp
     * @param value The value to store
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(@NotNull String value) {
        return set(Value.of(value));
    }

    /**
     * Ingest a string with a timestamp
     *
     * @param value The string to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(@NotNull String value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
