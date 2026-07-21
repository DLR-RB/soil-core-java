package soil.components;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.nodes.provider.ProviderNode;
import soil.nodes.provider.defaults.DefaultDataProviderNode;
import soil.nodes.provider.defaults.DefaultDoubleProviderNode;
import soil.nodes.provider.defaults.DefaultIntProviderNode;
import soil.nodes.provider.defaults.DefaultPathProviderNode;
import soil.nodes.provider.defaults.DefaultProviderNode;
import soil.nodes.provider.defaults.DefaultStringProviderNode;
import soil.nodes.provider.typed.DataProviderNode;
import soil.nodes.provider.typed.DoubleProviderNode;
import soil.nodes.provider.typed.IntProviderNode;
import soil.nodes.provider.typed.PathProviderNode;
import soil.nodes.provider.typed.StringProviderNode;


/**
 * A component that can provide values.
 *
 * The term `provider` was chosen to emphasize the fact that this type of component does not
 * send values by itself, but makes data available when requested.
 *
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
     * @param path The path of the sub-tree root
     * @param beforeOrAt The point in time of interest (null indicates end of time)
     * @param depth The maximum depth of the sub-tree
     * @return The full sub-tree at the path with the samples that were most recent at the specified time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant beforeOrAt, @Nullable Long depth) {
        return tree(path, null, beforeOrAt, depth,1l);
    }

    /**
     * Get the values of a tree at a point in time.
     * @param path The path of the sub-tree root
     * @param beforeOrAt The point in time of interest (null indicates end of time)
     * @return The full sub-tree at the path with the samples that were most recent at the specified time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant beforeOrAt) {
        return tree(path, beforeOrAt, null);
    }

    /**
     * Provides the values in a date range for a path.
     *
     * The sort order of the result is:
     * - ascending, if `end = nil`
     * - descending, if `end != nil` and `start = nil`
     * - ascending, if `start < end`
     * - descending, if `start > end`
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
        return tree(path, start, end, 0l, limit)
            .thenApply(SampleTree::samples);
    }

    /**
     * Get all samples at a path
     * @param path The path for which to get all samples.
     * @returns The samples at the path
     */
    default @NotNull CompletableFuture<@Nullable List<Sample>> samples(@NotNull Path path) {
        return samples(path, null, null, null);
    }

    /**
     * Provides the values in a date range for a path.
     *
     * The sort order of the result is:
     * - ascending, if `end = nil`
     * - descending, if `end != nil` and `start = nil`
     * - ascending, if `start` is earlier than `end`
     * - descending, if `start`is later than `end`
     *
     * @param path The requested path.
     * @param start The start of the requested interval (exclusive, `null` indicates from beginning of time)
     * @param end The end of the requested interval (inclusive, `null` indicates to end of time)
     * @return The values in the range, limit to the maximum count
     */
    default @NotNull CompletableFuture<@Nullable List<Sample>> samples(@NotNull Path path, @Nullable Instant start, @Nullable Instant end) {
        return samples(path, start, end, null);
    }

    /**
     * Get the value for a path at a specific point in time.
     *
     * The closest sample older than or equal to the provided timestamp is returned.
     * @param path The path of the sample
     * @param beforeOrAt The instant for which to get the value at the path.
     * @return The sample containing the value of the path at the given time.
     */
    default @NotNull CompletableFuture<@Nullable Sample> sample(@NotNull Path path, @Nullable Instant beforeOrAt) {
        return tree(path, null, beforeOrAt, 0l, 1l).thenApply(tree -> {
            List<Sample> samples = tree.samples();
            return samples.isEmpty() ? null : samples.getFirst();
        });
    }

    /**
     * Get the current value for a path.
     * @param path The path for which to get the value
     * @return The past value closest to the current time
     */
    default @NotNull CompletableFuture<@Nullable Sample> currentSample(@NotNull Path path) {
        return sample(path, Instant.now());
    }

    /**
     * Get the current values of a path, including sub-paths.
     * @param path The path of the sub-tree root
     * @param depth The maximum depth of the sub-tree to include
     * @return The specified sub-tree at the current point in time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> currentTree(@NotNull Path path, @Nullable Long depth) {
        return tree(path, null, Instant.now(), depth, 1l);
    }

    /**
     * Get the current values of a path, including all sub-paths.
     * @param path The path for which to get the tree.
     * @return The full sub-tree at the current point in time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> currentTree(@NotNull Path path) {
        return currentTree(path, null);
    }

    // MARK: Nodes

    default @NotNull ProviderNode at(@NotNull Path path) {
        return new DefaultProviderNode(this, path);
    }

    default @NotNull ProviderNode at(String... elements) {
        return at(Path.of(elements));
    }

    default @NotNull ProviderNode root() {
        return at(new Path());
    }

    default @NotNull IntProviderNode intNode(@NotNull String... elements) {
        return new DefaultIntProviderNode(this, Path.of(elements));
    }

    default @NotNull DoubleProviderNode doubleNode(@NotNull String... elements) {
        return new DefaultDoubleProviderNode(this, Path.of(elements));
    }

    default @NotNull StringProviderNode stringNode(@NotNull String... elements) {
        return new DefaultStringProviderNode(this, Path.of(elements));
    }

    default @NotNull DataProviderNode dataNode(@NotNull String... elements) {
        return new DefaultDataProviderNode(this, Path.of(elements));
    }

    default @NotNull PathProviderNode pathNode(@NotNull String... elements) {
        return new DefaultPathProviderNode(this, Path.of(elements));
    }
}
