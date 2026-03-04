package soil.nodes.receiver.typed;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import soil.nodes.receiver.ReceiverNode;
import soil.primitives.Value;


public interface DoubleReceiverNode extends ReceiverNode {

    /** Ingest a new double value with the current timestamp */
    default CompletableFuture<Void> set(double value) {
        return set(Value.of(value));
    }

    /**
     * Ingest a double with a timestamp
     *
     * @param value The double to store.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default CompletableFuture<Void> set(double value, @NotNull Instant timestamp) {
        return set(Value.of(value), timestamp);
    }
}
