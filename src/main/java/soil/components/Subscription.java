package soil.components;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import  soil.primitives.Path;

/**
 * Represents a subscription to a component.
 * <p>
 * All operations are asynchronous: they return a {@link CompletableFuture<Void>} (or a Request)
 * which can be awaited for completion or ignored if fire-and-forget is desired.
 * </p>
 */
public interface Subscription {

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @NotNull CompletableFuture<Void> include(Path path, Long depth);

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @NotNull CompletableFuture<Void> exclude(Path path, Long depth);

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    @NotNull CompletableFuture<Void> deleteRules(Path path, Long depth);

    /**
     * Cancel the subscription.
     *
     * @return a request handle that can be used to wait until cancellation is complete
     */
    @NotNull CompletableFuture<Void> cancel();
}
