package de.dlr.soil.components;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.nodes.receiver.typed.DataReceiverNode;
import de.dlr.soil.nodes.receiver.typed.DoubleReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultDataReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultDoubleReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultIntReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultPathReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultReceiverNode;
import de.dlr.soil.nodes.receiver.defaults.DefaultStringReceiverNode;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.log.DefaultLogger;
import de.dlr.soil.log.LogLevel;
import de.dlr.soil.log.Logger;
import de.dlr.soil.nodes.receiver.ReceiverNode;
import de.dlr.soil.nodes.receiver.typed.IntReceiverNode;
import de.dlr.soil.nodes.receiver.typed.PathReceiverNode;
import de.dlr.soil.nodes.receiver.typed.StringReceiverNode;


/**
 * A component that can receive values.
 * <br>
 * The name `Receiver` was chosen to indicate that data from other components can be received, without necessarily being requested.
 * <br>
 * Similar, but rejected terms include:
 * - Sink: Vaguely implies that data is consumed, but it may also be retransmitted or stored.
 * - Consumer: Implies that data is processed, but it may just be stored or forwarded
 * - Client: Ambiguous, a client may have much functionality, including sending data
 * - Subscriber: Implies that the component chooses which data to receive
 * - Listener: Also suggests that the component is actively looking for data
 */
public interface Receiver {

    /**
     * Receive a tree of samples.
     *
     * @param tree The tree to ingest
     * @param path The root path of the tree
     * @return A future to wait until the tree is ingested
     */
    @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path);

    /**
     * Receive samples for a path.
     * <br>
     * The default implementation creates a SampleTree and calls `accept(SampleTree, Path)`.
     *
     * @param samples the samples to store
     * @param path the path associated with the samples
     * @return a future that can be awaited for completion of the reception
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        return accept(new SampleTree(samples), path);
    }

    /**
     * Save a value for a path.
     *
     * @param value     The value to store.
     * @param path      The path of the value.
     * @param timestamp The timestamp associated with the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull Value value, @NotNull Path path, @NotNull Instant timestamp) {
        return accept(new Sample(value, timestamp), path);
    }

    /**
     * Accept a value for a path without a timestamp
     * @param value The value to write
     * @param path The path where the value should be written
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull Value value, @NotNull Path path) {
        return accept(new Sample(value), path);
    }

    /**
     * Accept a value at the root path.
     * @param value The value to write
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull Value value) {
        return accept(value, Path.empty());
    }

    /**
     * Accept a value at the root path.
     * @param value The value to write
     * @param timestamp The timestamp associated with the value
     * @return A future to wait for completion.
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull Value value, @NotNull Instant timestamp) {
        return accept(value, Path.empty(), timestamp);
    }

    /**
     * Accept a value for a path at the current time
     * @param value The value to write
     * @param path The path where the value should be written
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> acceptCurrent(@NotNull Value value, @NotNull Path path) {
        return accept(value, path, Instant.now());
    }

    /**
     * Accept a timestamped value for a path.
     *
     * @param sample The timestamped value to store.
     * @param path   The path of the value.
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> accept(@NotNull Sample sample, @NotNull Path path) {
        return accept(List.of(sample), path);
    }

    // MARK: Nodes

    /**
     * Get a node at a path that can receive values
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull ReceiverNode at(Path path) {
        return new DefaultReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive values
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull ReceiverNode at(String... components) {
        return at(Path.of(components));
    }

    /**
     * Get the root node
     * @return The node at the root of the tree
     */
    default @NotNull ReceiverNode root() {
        return at(new Path());
    }

    /**
     * Get a node at a path that can receive integers
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull IntReceiverNode intNode(@NotNull Path path) {
        return new DefaultIntReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive doubles
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull DoubleReceiverNode doubleNode(@NotNull Path path) {
        return new DefaultDoubleReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive strings
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull StringReceiverNode stringNode(@NotNull Path path) {
        return new DefaultStringReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive data
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull DataReceiverNode dataNode(@NotNull Path path) {
        return new DefaultDataReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive paths
     * @param path The path of the node
     * @return The node at the path
     */
    default @NotNull PathReceiverNode pathNode(@NotNull Path path) {
        return new DefaultPathReceiverNode(this, path);
    }

    /**
     * Get a node at a path that can receive integers
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull IntReceiverNode intNode(@NotNull String... components) {
        return intNode(Path.of(components));
    }

    /**
     * Get a node at a path that can receive doubles
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull DoubleReceiverNode doubleNode(@NotNull String... components) {
        return doubleNode(Path.of(components));
    }

    /**
     * Get a node at a path that can receive strings
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull StringReceiverNode stringNode(@NotNull String... components) {
        return stringNode(Path.of(components));
    }

    /**
     * Get a node at a path that can receive data
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull DataReceiverNode dataNode(@NotNull String... components) {
        return dataNode(Path.of(components));
    }

    /**
     * Get a node at a path that can receive paths
     * @param components The path of the node
     * @return The node at the path
     */
    default @NotNull PathReceiverNode pathNode(@NotNull String... components) {
        return pathNode(Path.of(components));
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

    /**
     * Create a logger that forwards log entries to the receiver as strings.
     * <br>
     * The log entries for the different levels are saved on sub-paths of the provided path,
     * with the node name equal to the log level string.
     * @param level The log level
     * @param path The path under which the logs should be saved
     * @return The logger for the path
     */
    default @NotNull Logger logger(@NotNull LogLevel level, @NotNull Path path) {
        return new DefaultLogger(path, this, level);
    }
}
