package soil.components;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.primitives.Path;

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
    CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth);
}
