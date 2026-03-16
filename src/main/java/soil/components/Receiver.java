package soil.components;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import soil.nodes.receiver.typed.DataReceiverNode;
import soil.nodes.receiver.typed.DoubleReceiverNode;
import soil.nodes.receiver.defaults.DefaultDataReceiverNode;
import soil.nodes.receiver.defaults.DefaultDoubleReceiverNode;
import soil.nodes.receiver.defaults.DefaultIntReceiverNode;
import soil.nodes.receiver.defaults.DefaultPathReceiverNode;
import soil.nodes.receiver.defaults.DefaultReceiverNode;
import soil.nodes.receiver.defaults.DefaultStringReceiverNode;
import soil.log.DefaultLogger;
import soil.log.LogLevel;
import soil.log.Logger;
import soil.nodes.receiver.ReceiverNode;
import soil.nodes.receiver.typed.IntReceiverNode;
import soil.nodes.receiver.typed.PathReceiverNode;
import soil.nodes.receiver.typed.StringReceiverNode;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;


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
     * @return a future that can be awaited for completion of the reception
     */
    @NotNull CompletableFuture<Void> receive(@NotNull List<Sample> samples, @NotNull Path path);

    /**
     * Receive a tree of samples.
     *
     * This function is implemented with a default function
     * that traverses the tree and stores all encountered samples.
     *
     * @param tree The tree to store
     * @param path The root path of the tree
     * @return A request handle to wait until the tree is stored
     */
    default @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            // Insert samples at this node
            if (!tree.samples().isEmpty()) {
                receive(tree.samples(), path).join();
            }

            // Recursively insert children
            for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
                Path childPath = path.appending(entry.getKey());
                receive(entry.getValue(), childPath).join();
            }
        });
    }

    /**
     * Save a value for a path.
     *
     * @param value     The value to store.
     * @param path      The path of the value.
     * @param timestamp The timestamp associated with the value.
     * @return A request handle.
     */
    default @NotNull CompletableFuture<Void> receive(@NotNull Value value, @NotNull Path path, @NotNull Instant timestamp) {
        return receive(new Sample(value, timestamp), path);
    }

    /**
     * Overload with default timestamp = current().
     */
    default @NotNull CompletableFuture<Void> receive(@NotNull Value value, @NotNull Path path) {
        return receive(value, path, Instant.now());
    }

    /**
     * Save a timestamped value for a path.
     *
     * @param sample The timestamped value to store.
     * @param path   The path of the value.
     * @return A request handle.
     */
    default @NotNull CompletableFuture<Void> receive(@NotNull Sample sample, @NotNull Path path) {
        return receive(List.of(sample), path);
    }

    // MARK: Nodes

    default @NotNull ReceiverNode at(Path path) {
        return new DefaultReceiverNode(this, path);
    }

    default @NotNull ReceiverNode at(String... elements) {
        return at(Path.of(elements));
    }

    default @NotNull ReceiverNode root() {
        return at(new Path());
    }

    default @NotNull IntReceiverNode intNode(@NotNull String... elements) {
        return new DefaultIntReceiverNode(this, Path.of(elements));
    }

    default @NotNull DoubleReceiverNode doubleNode(@NotNull String... elements) {
        return new DefaultDoubleReceiverNode(this, Path.of(elements));
    }

    default @NotNull StringReceiverNode stringNode(@NotNull String... elements) {
        return new DefaultStringReceiverNode(this, Path.of(elements));
    }

    default @NotNull DataReceiverNode dataNode(@NotNull String... elements) {
        return new DefaultDataReceiverNode(this, Path.of(elements));
    }

    default @NotNull PathReceiverNode pathNode(@NotNull String... elements) {
        return new DefaultPathReceiverNode(this, Path.of(elements));
    }

    // MARK: Logging

    /**
     * Create a logger that forwards log entries to the receiver as strings.
     * <br>
     * The log entries for the different levels are saved on sub-paths of the provided path,
     * with the node name equal to the log level string.
     * @param level The log level
     * @param path The path under which the logs should be saved
     * @return The logger for the path
     */
    default @NotNull Logger logger(@NotNull LogLevel level, @NotNull String... path) {
        return new DefaultLogger(Path.of(path), this, level);
    }

    default @NotNull Logger logger(@NotNull LogLevel level, @NotNull Path path) {
        return new DefaultLogger(path, this, level);
    }
}
