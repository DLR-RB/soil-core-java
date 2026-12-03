package de.dlr.soil.components;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Path;
import de.dlr.soil.log.HierarchicalLogger;
import de.dlr.soil.log.Logger;
import de.dlr.soil.nodes.storage.StorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultDataStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultDoubleStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultIntStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultPathStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultStringStorageNode;
import de.dlr.soil.nodes.storage.typed.DataStorageNode;
import de.dlr.soil.nodes.storage.typed.DoubleStorageNode;
import de.dlr.soil.nodes.storage.typed.IntStorageNode;
import de.dlr.soil.nodes.storage.typed.PathStorageNode;
import de.dlr.soil.nodes.storage.typed.StringStorageNode;

/**
 * A component that provides all operations required to store, retrieve, and delete data
 */
public interface Storage extends Provider, Receiver {

    /**
     * Delete data from storage.
     * @param path The path of the node targeted for the deletion.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full subtree.
     * @param limitPerNode The maximum number of samples to delete for each node, selected in the same order as for
     *                     requests (see {@link Provider#tree}). `null` deletes all samples in the interval.
     * @return A future that can be awaited for completion.
     */
    @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode);

    /**
     * Delete all samples in an interval from storage.
     * @param path The path of the node targeted for the deletion.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full subtree.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        return delete(path, start, end, depth, null);
    }

    /**
     * Delete all data
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> delete() {
        return delete(Path.empty());
    }

    /**
     * Delete all history for a path.
     * @param path The path of the node targeted for the deletion.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> deleteHistory(@NotNull Path path) {
        return delete(path, null, null, 0L);
    }

    /**
     * Delete all history of the complete subtree.
     * @param path The path of the node targeted for the deletion.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> delete(@NotNull Path path) {
        return delete(path, null, null, null);
    }

    // MARK: Nodes

    /**
     * Get a node at a path that can store data
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull StorageNode at(@NotNull Path path) {
        return new DefaultStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store data
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull StorageNode at(String... components) {
        return at(Path.of(components));
    }

    /**
     * Get the root node that can store data
     * @return The root node
     */
    default @NotNull StorageNode root() {
        return at(new Path());
    }

    /**
     * Get a node at a path that can store integers
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull IntStorageNode intNode(@NotNull Path path) {
        return new DefaultIntStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store doubles
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull DoubleStorageNode doubleNode(@NotNull Path path) {
        return new DefaultDoubleStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store strings
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull StringStorageNode stringNode(@NotNull Path path) {
        return new DefaultStringStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store data
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull DataStorageNode dataNode(@NotNull Path path) {
        return new DefaultDataStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store paths
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull PathStorageNode pathNode(@NotNull Path path) {
        return new DefaultPathStorageNode(this, path);
    }

    /**
     * Get a node at a path that can store integers
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull IntStorageNode intNode(@NotNull String... components) {
        return new DefaultIntStorageNode(this, Path.of(components));
    }

    /**
     * Get a node at a path that can store doubles
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull DoubleStorageNode doubleNode(@NotNull String... components) {
        return new DefaultDoubleStorageNode(this, Path.of(components));
    }

    /**
     * Get a node at a path that can store strings
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull StringStorageNode stringNode(@NotNull String... components) {
        return new DefaultStringStorageNode(this, Path.of(components));
    }

    /**
     * Get a node at a path that can store data
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull DataStorageNode dataNode(@NotNull String... components) {
        return new DefaultDataStorageNode(this, Path.of(components));
    }

    /**
     * Get a node at a path that can store paths
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull PathStorageNode pathNode(@NotNull String... components) {
        return new DefaultPathStorageNode(this, Path.of(components));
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
