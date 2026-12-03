package de.dlr.soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

/**
 * An actor provides run() functions to execute operations on a serial queue.
 * <br>
 * The operations run on a single daemon thread, so that actors don't prevent the JVM from exiting.
 * After {@link #shutdown()}, new operations are rejected with a failed future.
 */
public class Actor {

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "soil-actor-" + getClass().getSimpleName());
        thread.setDaemon(true);
        return thread;
    });

    /**
     * Initialize the actor queue
     */
    protected Actor() {
    }

    /**
     * Run an operation on the actor queue, and return a future
     * @param runnable The operation to run
     * @return The future that completes when the operation is finished,
     * or completes exceptionally if the operation fails or the actor is shut down
     */
    protected CompletableFuture<Void> run(Runnable runnable) {
        try {
            return CompletableFuture.runAsync(runnable, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * Run an operation on the actor queue, and return a future
     * @param <U> The type of the result produced by the operation.
     * @param supplier The operation to run
     * @return The future that completes when the operation is finished,
     * or completes exceptionally if the operation fails or the actor is shut down
     */
    protected <U> CompletableFuture<U> run(Supplier<U> supplier) {
        try {
            return CompletableFuture.supplyAsync(supplier, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * Stop the execution of the actor.
     * Operations already queued are still executed, new operations are rejected.
     */
    public void shutdown() {
        if (executor.isShutdown()) {
            return;
        }
        executor.shutdown();
    }
}
