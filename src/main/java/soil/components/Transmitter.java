package soil.components;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;

/**
 * A transmitter is a component that can send data over a connection.
 */
public interface Transmitter {

    /**
     * Send samples for a path.
     * Should return immediately; completion can be awaited on the returned future.
     *
     * @param samples the samples to send
     * @param path the path associated with the samples
     * @return a future that can be awaited for completion of the transmission request
     */
    @NotNull CompletableFuture<Void> send(@NotNull List<Sample> samples, @NotNull Path path);

    /**
     * Send a tree of samples.
     *
     * This function is implemented with a default function
     * that traverses the tree and sends all encountered samples.
     *
     * @param tree The tree to send
     * @param path The root path of the tree
     * @return A request handle to wait until the tree is sent
     */
    default @NotNull CompletableFuture<Void> send(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            // Insert samples at this node
            if (!tree.samples().isEmpty()) {
                send(tree.samples(), path).join();
            }

            // Recursively insert children
            for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
                Path childPath = path.appending(entry.getKey());
                send(entry.getValue(), childPath).join();
            }
        });
    }

    /**
     * Send a value for a path.
     *
     * @param value     The value to send.
     * @param path      The path of the value.
     * @param timestamp The timestamp associated with the value.
     * @return A request handle.
     */
    default @NotNull CompletableFuture<Void> send(@NotNull Value value, @NotNull Path path, @NotNull Instant timestamp) {
        return send(new Sample(value, timestamp), path);
    }

    /**
     * Send a value for a path with the current time.
     *
     * @param value     The value to send.
     * @param path      The path of the value.
     * @return A request handle.
     */
    default @NotNull CompletableFuture<Void> send(@NotNull Value value, @NotNull Path path) {
        return send(value, path, Instant.now());
    }

    /**
     * Send a timestamped value for a path.
     *
     * @param sample The timestamped value to send.
     * @param path   The path of the value.
     * @return A request handle.
     */
    default @NotNull CompletableFuture<Void> send(@NotNull Sample sample, @NotNull Path path) {
        return send(List.of(sample), path);
    }

}
