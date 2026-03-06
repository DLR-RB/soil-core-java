package soil.storage;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class Actor {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    protected CompletableFuture<Void> run(Runnable runnable) {
        return CompletableFuture.runAsync(runnable, executor);
    }

    protected <U> CompletableFuture<U> run(Supplier<U> supplier) {
        return CompletableFuture.supplyAsync(supplier, executor);
    }
}
