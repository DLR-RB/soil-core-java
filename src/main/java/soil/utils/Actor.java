package soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class Actor {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);

    /**
     * Run an operation on the actor queue, and return a future
     * @param runnable The operation to run
     * @return The future that completes when the operation is finished
     */
    protected CompletableFuture<Void> run(Runnable operation) {
        return runAsync(() -> {
            operation.run();
            return CompletableFuture.completedFuture(null);
        });
    }

    /**
     * Run an operation on the actor queue, and return a future
     * @param runnable The operation to run
     * @return The future that completes when the operation is finished
     */
    protected <U> CompletableFuture<U> run(Supplier<U> supplier) {
        return CompletableFuture.supplyAsync(supplier, executor);
    }

    protected synchronized CompletableFuture<Void> runAsync(
            Supplier<CompletionStage<Void>> operation) {

        tail = tail.thenComposeAsync(
                ignored -> operation.get(),
                executor
        );

        return tail;
    }
}
