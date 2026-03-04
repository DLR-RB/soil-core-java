package soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import soil.nodes.receiver.ReceiverNode;
import soil.primitives.Path;
import soil.primitives.Value;


public interface PathReceiverNode extends ReceiverNode {

    /** Ingest a new path value with the current timestamp */
    default CompletableFuture<Void> set(@NotNull Path value) {
        return set(Value.of(value));
    }

    /**
     * Ingest a path with a timestamp
     *
     * @param value The path to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completiona
     */
    default CompletableFuture<Void> set(@NotNull Path value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
