package soil.components;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import soil.primitives.Path;

/**
 * A component that provides all operations required to store, retrieve, and delete data
 */
public interface Storage extends Provider, Receiver {

    /**
     * Delete data from storage.
     * Returns a future that can be awaited for completion.
     */
    CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth);
}
