package soil.components;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;


import soil.primitives.SampleTree;
import soil.primitives.Path;
import soil.primitives.Sample;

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
     * May take time; uses virtual threads or async internally.
     *
     * @param path the requested path
     * @param start the start of the interval (exclusive)
     * @param end the end of the interval (inclusive)
     * @param depth the number of levels to include below the path
     * @param limitPerNode max samples per node
     * @return a SampleTree
     */
    CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode);

    /**
     * Get the values of a path at a specific point in time,
     * including sub-paths.
     */
    default CompletableFuture<SampleTree> tree(
        @NotNull Path path,
        @Nullable Instant beforeOrAt,
        @Nullable Long depth
    ) {
        return tree(
            path,
            null,
            beforeOrAt,
            depth,
            1l
        );
    }

    /**
     * Overload with depth = null
     */
    default CompletableFuture<SampleTree> tree(
        Path path,
        Instant beforeOrAt
    ) {
        return tree(path, beforeOrAt, null);
    }

    /**
     * Provides the values in a date range for a path.
     */
    default CompletableFuture<List<Sample>> samples(
        @NotNull Path path,
        @Nullable Instant from,
        @Nullable Instant to,
        @Nullable Long limit
    ) {

        return tree(
            path,
            from,
            to,
            0l,
            limit
        ).thenApply(SampleTree::samples);
    }

    /**
     * Overloads for default parameters
     */
    default CompletableFuture<List<Sample>> samples(@NotNull Path path) {
        return samples(path, null, null, null);
    }

    default CompletableFuture<List<Sample>> samples(
        @NotNull Path path,
        @Nullable Instant from,
        @Nullable Instant to
    ) {
        return samples(path, from, to, null);
    }

    /**
     * Get the value for a path at a specific point in time.
     */
    default CompletableFuture<Sample> sample(@NotNull Path path, @Nullable Instant beforeOrAt) {

        return tree(
            path,
            null,
            beforeOrAt,
            0l,
            1l
        ).thenApply(tree -> {

            var samples = tree.samples();
            return samples.isEmpty() ? null : samples.getFirst();

        });
    }

    /**
     * Get the current value for a path.
     */
    default CompletableFuture<Sample> currentSample(@NotNull Path path) {
        return sample(path, Instant.now());
    }

    /**
     * Get the current values of a path, including sub-paths.
     */
    default CompletableFuture<SampleTree> currentTree(@NotNull Path path, @Nullable Long depth) {
        return tree(
            path,
            null,
            Instant.now(),
            depth,
            1l
        );
    }

    /**
     * Get the current values of a path, including all sub-paths.
     */
    default CompletableFuture<SampleTree> currentTree(@NotNull Path path) {
        return currentTree(path, null);
    }
}
