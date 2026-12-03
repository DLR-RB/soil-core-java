package de.dlr.soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.ReceiverNode;

/**
 * A node that can receive paths
 */
public interface PathReceiverNode extends ReceiverNode {

    /**
     * Ingest a new path value with the current timestamp
     * @param value The new value to set
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(@NotNull Path value) {
        return set(Value.of(value));
    }

    /**
     * Ingest a path with a timestamp
     *
     * @param value The path to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> set(@NotNull Path value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
