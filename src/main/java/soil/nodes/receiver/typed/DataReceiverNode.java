package soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import soil.nodes.receiver.ReceiverNode;
import soil.primitives.Value;


public interface DataReceiverNode extends ReceiverNode {

    /** Ingest a new data value with the current timestamp */
    default CompletableFuture<Void> set(@NotNull byte[] value) {
        return set(Value.of(value));
    }

    /**
     * Ingest data with a timestamp
     *
     * @param value The data to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completiona
     */
    default CompletableFuture<Void> set(@NotNull byte[] value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
