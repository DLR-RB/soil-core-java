package de.dlr.soil.nodes.receiver;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.defaults.DefaultReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultDataReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultDoubleReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultIntReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultPathReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultStringReceiverNode;
import de.dlr.soil.nodes.receiver.typed.DataReceiverNode;
import de.dlr.soil.nodes.receiver.typed.DoubleReceiverNode;
import de.dlr.soil.nodes.receiver.typed.IntReceiverNode;
import de.dlr.soil.nodes.receiver.typed.PathReceiverNode;
import de.dlr.soil.nodes.receiver.typed.StringReceiverNode;
import de.dlr.soil.nodes.tree.TreeNode;

/**
 * A node in the tree of a receiver.
 */
public interface ReceiverNode extends TreeNode {

    /**
     * The receiver attached to this node
     * @return The receiver of the data
     * */
    @NotNull Receiver receiver();

    // MARK: Set

    /**
     * Ingest a new value with the current timestamp
     * @param value The new value for the node
     * @return A future to wait for completion
     * */
    default CompletableFuture<Void> set(@NotNull Value value) {
        return receiver().acceptCurrent(value, path());
    }

    /**
     * Set the node to null.
     * @return A future to wait for completion.
     */
    default CompletableFuture<Void> setNull() {
        return set(Value.nullValue());
    }

    /**
     * Ingest a value with a timestamp
     *
     * @param value The value to store.
     * @param timestamp The timestamp associated with the value.
     * @return A request handle.
     */
    default CompletableFuture<Void> set(@NotNull Value value, @NotNull Instant timestamp) {
        return receiver().accept(value, path(), timestamp);
    }

    /**
     * Ingest a new timestamped value
     * @param sample The sample to set
     * @return A future to wait for completion
     * */
    default CompletableFuture<Void> set(Sample sample) {
        return receiver().accept(sample, path());
    }

    /**
     * Ingest samples for the node.
     *
     * @param samples the samples to store
     * @return a future that can be awaited for completion of the reception
     */
    default CompletableFuture<Void> set(@NotNull List<Sample> samples) {
        return receiver().accept(samples, path());
    }

    /**
     * Ingest a tree
     *
     * @param tree The tree to store
     * @return A request handle to wait until the tree is stored
     */
    default CompletableFuture<Void> set(@NotNull SampleTree tree) {
        return receiver().accept(tree, path());
    }

    /**
     * Create a generic node for a child of this node.
     * @param name The name of the child.
     * @return The node representing the child.
     */
    default @NotNull ReceiverNode child(@NotNull String name) {
        return new DefaultReceiverNode(receiver(), path().appending(name));
    }

    // MARK: Children

    /**
     * Create a typed node for a child of this node that receives integers.
     * @param name The name of the child
     * @return The integer node
     */
    default @NotNull IntReceiverNode intChild(@NotNull String name) {
        return new DefaultIntReceiverNode(receiver(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that receives doubles.
     * @param name The name of the child
     * @return The double node
     */
    default @NotNull DoubleReceiverNode doubleChild(@NotNull String name) {
        return new DefaultDoubleReceiverNode(receiver(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that receives strings.
     * @param name The name of the child
     * @return The string node
     */
    default @NotNull StringReceiverNode stringChild(@NotNull String name) {
        return new DefaultStringReceiverNode(receiver(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that receives data.
     * @param name The name of the child
     * @return The data node
     */
    default @NotNull DataReceiverNode dataChild(@NotNull String name) {
        return new DefaultDataReceiverNode(receiver(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that receives paths.
     * @param name The name of the child
     * @return The path node
     */
    default @NotNull PathReceiverNode pathChild(@NotNull String name) {
        return new DefaultPathReceiverNode(receiver(), path().appending(name));
    }
}
