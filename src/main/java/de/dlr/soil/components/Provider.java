package de.dlr.soil.components;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.nodes.provider.ProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultDataProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultDoubleProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultIntProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultPathProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultProviderNode;
import de.dlr.soil.nodes.provider.defaults.DefaultStringProviderNode;
import de.dlr.soil.nodes.provider.typed.DataProviderNode;
import de.dlr.soil.nodes.provider.typed.DoubleProviderNode;
import de.dlr.soil.nodes.provider.typed.IntProviderNode;
import de.dlr.soil.nodes.provider.typed.PathProviderNode;
import de.dlr.soil.nodes.provider.typed.StringProviderNode;


/**
 * A component that can provide values.
 * <br>
 * The term `provider` was chosen to emphasize the fact that this type of component does not
 * send values by itself, but makes data available when requested.
 * <br>
 * - Note: In other contexts, a provider may also be called a data source, sender, producer, publisher, transmitter, or writer.
 */
public interface Provider {

    /**
     * Retrieve a tree for a given path and interval.
     *
     * @param path The requested path
     * @param start The start of the interval (exclusive). Defaults to beginning of time
     * @param end The end of the interval (inclusive). Defaults to end of time
     * @param depth The number of levels to include below the path
     * @param limitPerNode The maximum number of samples for each node in the tree
     * @return The requested tree
     */
    @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode);

    /**
     * Get the values of a path at a specific point in time, including sub-paths.
     * @param path The path of the subtree root
     * @param beforeOrAt The point in time of interest (null indicates end of time)
     * @param depth The maximum depth of the subtree
     * @return The full subtree at the path with the samples that were most recent at the specified time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant beforeOrAt, @Nullable Long depth) {
        return tree(path, null, beforeOrAt, depth, 1L);
    }

    /**
     * Get the values of a tree at a point in time.
     * @param path The path of the subtree root
     * @param beforeOrAt The point in time of interest (null indicates end of time)
     * @return The full subtree at the path with the samples that were most recent at the specified time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant beforeOrAt) {
        return tree(path, beforeOrAt, null);
    }

    /**
     * Get all values at the current time
     * @return The full tree contained in this provider
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> tree() {
        return tree(Path.empty(), null);
    }

    /**
     * Provides the values in a date range for a path.
     * <br>
     * The sort order of the result is:
     * - descending, if `start = nil`
     * - ascending, if `start != nil` and `end = nil`
     * - ascending, if `start` smaller `end`
     * - descending, if `start` larger `end`
     *
     * @param path The requested path.
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @param limit The maximum number of values to return (defaults to `nil`, e.g. no limit), applied in sort order
     * @return The values in the range, limit to the maximum count
     */
    default @NotNull CompletableFuture<@NotNull List<Sample>> samples(
        @NotNull Path path,
        @Nullable Instant start,
        @Nullable Instant end,
        @Nullable Long limit
    ) {
        return tree(path, start, end, 0L, limit)
            .thenApply(SampleTree::samples);
    }

    /**
     * Get all samples at a path
     * @param path The path for which to get all samples.
     * @return The samples at the path
     */
    default @NotNull CompletableFuture<@NotNull List<Sample>> samples(@NotNull Path path) {
        return samples(path, null, null, null);
    }

    /**
     * Provides the values in a date range for a path.
     * <br>
     * The sort order of the result is:
     * - descending, if `start = nil`
     * - ascending, if `start != nil` and `end = nil`
     * - ascending, if `start` is earlier than `end`
     * - descending, if `start` is later than `end`
     *
     * @param path The requested path.
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @return The values in the range, limit to the maximum count
     */
    default @NotNull CompletableFuture<@NotNull List<Sample>> samples(@NotNull Path path, @Nullable Instant start, @Nullable Instant end) {
        return samples(path, start, end, null);
    }

    /**
     * Get the value for a path at a specific point in time.
     * <br>
     * The closest sample older than or equal to the provided timestamp is returned.
     * @param path The path of the sample
     * @param beforeOrAt The instant for which to get the value at the path.
     * @return The sample containing the value of the path at the given time.
     */
    default @NotNull CompletableFuture<@Nullable Sample> sample(@NotNull Path path, @Nullable Instant beforeOrAt) {
        return tree(path, null, beforeOrAt, 0L, 1L).thenApply(tree -> {
            List<Sample> samples = tree.samples();
            return samples.isEmpty() ? null : samples.getFirst();
        });
    }

    /**
     * Get the current value for a path.
     * <br>
     * The current value is the newest sample, requested with a count of 1 and neither start nor end.
     * It doesn't depend on the clock of this component, since SOIL doesn't define which time is used for timestamps.
     * @param path The path for which to get the value
     * @return The newest sample at the path, or `null` if there is none
     */
    default @NotNull CompletableFuture<@Nullable Sample> currentSample(@NotNull Path path) {
        return sample(path, null);
    }

    /**
     * Get the current values of a path, including sub-paths.
     * <br>
     * The current value of each node is its newest sample, see {@link #currentSample(Path)}.
     * @param path The path of the subtree root
     * @param depth The maximum depth of the subtree to include
     * @return The specified subtree with the newest sample of each node.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> currentTree(@NotNull Path path, @Nullable Long depth) {
        return tree(path, null, null, depth, 1L);
    }

    /**
     * Get the current values of a path, including all sub-paths.
     * @param path The path for which to get the tree.
     * @return The full subtree with the newest sample of each node.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> currentTree(@NotNull Path path) {
        return currentTree(path, null);
    }

    // MARK: Nodes

    /**
     * Get a node at a path that can provide values
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull ProviderNode at(@NotNull Path path) {
        return new DefaultProviderNode(this, path);
    }

    /**
     * Get a node at a path that can provide values
     * @param elements The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull ProviderNode at(String... elements) {
        return at(Path.of(elements));
    }

    /**
     * Get the root node that can provide values
     * @return The node to access values at the path
     */
    default @NotNull ProviderNode root() {
        return at(new Path());
    }

    /**
     * Get a node at a path that can provide integers
     * @param components The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull IntProviderNode intNode(@NotNull String... components) {
        return intNode(Path.of(components));
    }

    /**
     * Get a node at a path that can provide doubles
     * @param components The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull DoubleProviderNode doubleNode(@NotNull String... components) {
        return doubleNode(Path.of(components));
    }

    /**
     * Get a node at a path that can provide strings
     * @param components The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull StringProviderNode stringNode(@NotNull String... components) {
        return stringNode(Path.of(components));
    }

    /**
     * Get a node at a path that can provide data
     * @param components The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull DataProviderNode dataNode(@NotNull String... components) {
        return dataNode(Path.of(components));
    }

    /**
     * Get a node at a path that can provide paths
     * @param components The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull PathProviderNode pathNode(@NotNull String... components) {
        return pathNode(Path.of(components));
    }

    /**
     * Get a node at a path that can provide integers
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull IntProviderNode intNode(@NotNull Path path) {
        return new DefaultIntProviderNode(this, path);
    }

    /**
     * Get a node at a path that can provide doubles
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull DoubleProviderNode doubleNode(@NotNull Path path) {
        return new DefaultDoubleProviderNode(this, path);
    }

    /**
     * Get a node at a path that can provide strings
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull StringProviderNode stringNode(@NotNull Path path) {
        return new DefaultStringProviderNode(this, path);
    }

    /**
     * Get a node at a path that can provide data
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull DataProviderNode dataNode(@NotNull Path path) {
        return new DefaultDataProviderNode(this, path);
    }

    /**
     * Get a node at a path that can provide paths
     * @param path The path of the node in the tree
     * @return The node to access values at the path
     */
    default @NotNull PathProviderNode pathNode(@NotNull Path path) {
        return new DefaultPathProviderNode(this, path);
    }
}
