package soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * An actor provides run() functions to execute operations on a serial queue.
 */
public class Actor {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    /**
     * Initialize the actor queue
     */
    protected Actor() {
    }

    /**
     * Run an operation on the actor queue, and return a future
     * @param runnable The operation to run
     * @return The future that completes when the operation is finished
     */
    protected CompletableFuture<Void> run(Runnable runnable) {
        return CompletableFuture.runAsync(runnable, executor);
    }

    /**
     * Run an operation on the actor queue, and return a future
     * @param <U> The type of the result produced by the operation.
     * @param supplier The operation to run
     * @return The future that completes when the operation is finished
     */
    protected <U> CompletableFuture<U> run(Supplier<U> supplier) {
        return CompletableFuture.supplyAsync(supplier, executor);
    }

    /**
     * Stop the execution of the actor
     */
    public void shutdown() {
        if (executor.isShutdown()) {
            return;
        }
        executor.shutdown();
    }
}
