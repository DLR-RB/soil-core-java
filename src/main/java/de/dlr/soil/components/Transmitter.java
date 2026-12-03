package de.dlr.soil.components;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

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
     * <br>
     * This function is implemented with a default function
     * that traverses the tree and sends all encountered samples.
     *
     * @param tree The tree to send
     * @param path The root path of the tree
     * @return A request handle to wait until the tree is sent
     */
    default @NotNull CompletableFuture<Void> send(@NotNull SampleTree tree, @NotNull Path path) {
        CompletableFuture<Void> result;

        // Insert samples at this node
        if (!tree.samples().isEmpty()) {
            result = send(tree.samples(), path);
        } else {
            result = CompletableFuture.completedFuture(null);
        }

        // Recursively insert children
        for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
            Path childPath = path.appending(entry.getKey());
            result = result.thenCompose(v -> send(entry.getValue(), childPath));
        }
        return result;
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
