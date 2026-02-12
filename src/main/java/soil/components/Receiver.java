package soil.components;

import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.primitives.Path;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A component that can receive values.
 *
 * The name `Receiver` was chosen to indicate that data from other components can be received, without necessarily being requested.
 *
 * Similar, but rejected terms include:
 * - Sink: Vaguely implies that data is consumed, but it may also be retransmitted or stored.
 * - Consumer: Implies that data is processed, but it may just be stored or forwarded
 * - Client: Ambiguous, a client may have much functionality, including sending data
 * - Subscriber: Implies that the component chooses which data to receive
 * - Listener: Also suggests that the component is actively looking for data
 */
public interface Receiver {

    /**
     * Receive samples for a path.
     * Should return immediately; completion can be awaited on the returned future.
     *
     * @param samples the samples to store
     * @param path the path associated with the samples
     * @return a Request that can be awaited for completion
     */
    CompletableFuture<Void> receive(List<Sample> samples, Path path);

    /**
     * Default implementation: Receive a tree of samples recursively.
     *
     * @param tree The tree to store
     * @param path The root path of the tree
     * @return A request handle to wait until the tree is stored
     */
    default CompletableFuture<Void> receive(SampleTree tree, Path path) {

        CompletableFuture<Void> future = new CompletableFuture<>();

        // Run asynchronously
        Thread.ofVirtual().start(() -> {
            try {
                // Insert samples at this node
                if (!tree.samples().isEmpty()) {
                    receive(tree.samples(), path).get();
                }

                // Recursively insert children
                for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
                    Path childPath = path.appending(entry.getKey());
                    receive(entry.getValue(), childPath).get();
                }

                future.complete(null);
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });

        return future;
    }

    /**
     * Save a value for a path.
     *
     * @param value     The value to store.
     * @param path      The path of the value.
     * @param timestamp The timestamp associated with the value.
     * @return A request handle.
     */
    default CompletableFuture<Void> receive(Value value, Path path, Instant timestamp) {
        return receive(
            new Sample(value, timestamp),
            path
        );
    }

    /**
     * Overload with default timestamp = current().
     */
    default CompletableFuture<Void> receive(Value value, Path path) {
        return receive(value, path, Instant.now());
    }

    /**
     * Save a timestamped value for a path.
     *
     * @param sample The timestamped value to store.
     * @param path   The path of the value.
     * @return A request handle.
     */
    default CompletableFuture<Void> receive(Sample sample, Path path) {
        return receive(
            List.of(sample),
            path
        );
    }
}
