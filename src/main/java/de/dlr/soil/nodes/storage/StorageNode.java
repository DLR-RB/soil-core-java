package de.dlr.soil.nodes.storage;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Provider;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.components.Storage;
import de.dlr.soil.nodes.provider.ProviderNode;
import de.dlr.soil.nodes.receiver.ReceiverNode;
import de.dlr.soil.nodes.storage.defaults.DefaultDataStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultDoubleStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultIntStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultPathStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultStringStorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultStorageNode;
import de.dlr.soil.nodes.storage.typed.DataStorageNode;
import de.dlr.soil.nodes.storage.typed.DoubleStorageNode;
import de.dlr.soil.nodes.storage.typed.IntStorageNode;
import de.dlr.soil.nodes.storage.typed.PathStorageNode;
import de.dlr.soil.nodes.storage.typed.StringStorageNode;

/**
 * A node that provides storage
 */
public interface StorageNode extends ProviderNode, ReceiverNode {

    /**
     * The storage to which this node belongs
     * @return The underlying storage
     */
    @NotNull Storage storage();

    /**
     * Get the receiver of the node
     * @return The current receiver
     */
    default @NotNull Receiver receiver() {
        return storage();
    }

    /**
     * Get the provider of the node
     * @return The current provider
     */
    default @NotNull Provider provider() {
        return storage();
    }

    /**
     * Create a generic node for a child of this node.
     * @param name The name of the child.
     * @return The node representing the child.
     */
    default @NotNull StorageNode child(@NotNull String name) {
        return new DefaultStorageNode(storage(), path().appending(name));
    }

    // MARK: Deletion

    /**
     * Delete data from storage.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full sub-tree.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
        return delete(start, end, depth, null);
    }

    /**
     * Delete a limited number of samples in an interval.
     * @param start The start of the interval to delete (exclusive, `null` indicates from beginning of time)
     * @param end The end of the interval to delete (inclusive, `null` indicates to end of time)
     * @param depth The number of levels to include for deletion below the given path, `null` means the full sub-tree.
     * @param limitPerNode The maximum number of samples to delete for each node, selected in the order of requests (`null` deletes all)
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> delete(@Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        return storage().delete(path(), start, end, depth, limitPerNode);
    }

    /**
     * Delete all history for a path.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> deleteHistory() {
        return delete(null, null, 0L);
    }

    /**
     * Delete all history of the complete subtree.
     * @return A future that can be awaited for completion.
     */
    default @NotNull CompletableFuture<Void> deleteTree() {
        return delete(null, null, null);
    }

    // MARK: Children

    /**
     * Create a typed node for a child of this node that stores integers.
     * @param name The name of the child
     * @return The integer node
     */
    default @NotNull IntStorageNode intChild(@NotNull String name) {
        return new DefaultIntStorageNode(storage(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that stores doubles.
     * @param name The name of the child
     * @return The double node
     */
    default @NotNull DoubleStorageNode doubleChild(@NotNull String name) {
        return new DefaultDoubleStorageNode(storage(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that stores strings.
     * @param name The name of the child
     * @return The string node
     */
    default @NotNull StringStorageNode stringChild(@NotNull String name) {
        return new DefaultStringStorageNode(storage(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that stores data.
     * @param name The name of the child
     * @return The data node
     */
    default @NotNull DataStorageNode dataChild(@NotNull String name) {
        return new DefaultDataStorageNode(storage(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that stores paths.
     * @param name The name of the child
     * @return The path node
     */
    default @NotNull PathStorageNode pathChild(@NotNull String name) {
        return new DefaultPathStorageNode(storage(), path().appending(name));
    }
}
