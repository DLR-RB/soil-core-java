package soil.components;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.log.HierarchicalLogger;
import soil.log.Logger;
import soil.nodes.storage.StorageNode;
import soil.nodes.storage.defaults.DefaultDataStorageNode;
import soil.nodes.storage.defaults.DefaultDoubleStorageNode;
import soil.nodes.storage.defaults.DefaultIntStorageNode;
import soil.nodes.storage.defaults.DefaultPathStorageNode;
import soil.nodes.storage.defaults.DefaultStorageNode;
import soil.nodes.storage.defaults.DefaultStringStorageNode;
import soil.nodes.storage.typed.DataStorageNode;
import soil.nodes.storage.typed.DoubleStorageNode;
import soil.nodes.storage.typed.IntStorageNode;
import soil.nodes.storage.typed.PathStorageNode;
import soil.nodes.storage.typed.StringStorageNode;

/**
 * A component that provides all operations required to store, retrieve, and delete data
 */
public interface Storage extends Provider, Receiver {

    /**
     * Delete data from storage.
     * @param path The path of the node targeted for the delete.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full sub-tree.
     * @return A future that can be awaited for completion.
     */
    @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth);

    /**
     * Delete all history for a path.
     * @param path The path of the node targeted for the delete.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> deleteHistory(@NotNull Path path) {
        return delete(path, null, null, 0L);
    }

    /**
     * Delete all history of the complete subtree.
     * @param path The path of the node targeted for the delete.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> deleteTree(@NotNull Path path) {
        return delete(path, null, null, null);
    }

    // MARK: Nodes

    default @NotNull StorageNode at(Path path) {
        return new DefaultStorageNode(this, path);
    }

    default @NotNull StorageNode at(String... elements) {
        return at(Path.of(elements));
    }

    default @NotNull StorageNode root() {
        return at(new Path());
    }

    default @NotNull IntStorageNode intNode(@NotNull String... elements) {
        return new DefaultIntStorageNode(this, Path.of(elements));
    }

    default @NotNull DoubleStorageNode doubleNode(@NotNull String... elements) {
        return new DefaultDoubleStorageNode(this, Path.of(elements));
    }

    default @NotNull StringStorageNode stringNode(@NotNull String... elements) {
        return new DefaultStringStorageNode(this, Path.of(elements));
    }

    default @NotNull DataStorageNode dataNode(@NotNull String... elements) {
        return new DefaultDataStorageNode(this, Path.of(elements));
    }

    default @NotNull PathStorageNode pathNode(@NotNull String... elements) {
        return new DefaultPathStorageNode(this, Path.of(elements));
    }

    // MARK: Logging

    /**
     * Create a hierarchical logger that forwards log entries to the receiver as strings,
     * and gets the log level from this storage, or from a parent logger.
     * <br>
     * The log entries for the different levels are saved on sub-paths of the provided path,
     * with the node name equal to the log level string.
     * @param path The path under which the logs should be saved
     * @return The logger for the path
     */
    default @NotNull Logger logger(@NotNull String... path) {
        return logger(Arrays.asList(path));
    }

    /**
     * Create a hierarchical logger that forwards log entries to the receiver as strings,
     * and gets the log level from this storage, or from a parent logger.
     * <br>
     * The log entries for the different levels are saved on sub-paths of the provided path,
     * with the node name equal to the log level string.
     * @param path The path under which the logs should be saved
     * @return The logger for the path
     */
    default @NotNull Logger logger(@NotNull Path path) {
        return logger(path.getComponents());
    }

    /**
     * Create a hierarchical logger that forwards log entries to the receiver as strings,
     * and gets the log level from this storage, or from a parent logger.
     * <br>
     * The log entries for the different levels are saved on sub-paths of the provided path,
     * with the node name equal to the log level string.
     * @param path The path under which the logs should be saved
     * @return The logger for the path
     */
    private @NotNull Logger logger(@NotNull List<String> path) {
        HierarchicalLogger current = new HierarchicalLogger(this);
        // Create the chain of loggers to allow hierarchical log levels
        for (String component: path) {
            current = current.child(component);
        }
        return current;
    }
}
