package de.dlr.soil.utils;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class ActorTests {

    static final class Counter extends Actor {
        private int value = 0;

        CompletableFuture<Integer> increment() {
            return run(() -> ++value);
        }

        CompletableFuture<Void> fail() {
            return run(() -> {
                throw new IllegalStateException("failure");
            });
        }

        CompletableFuture<Boolean> isDaemon() {
            return run(() -> Thread.currentThread().isDaemon());
        }
    }

    @Test
    void operationsRunInOrder() {
        Counter counter = new Counter();
        CompletableFuture<Integer> last = null;
        for (int i = 0; i < 1000; i++) {
            last = counter.increment();
        }
        assertEquals(1000, last.join());
        counter.shutdown();
    }

    @Test
    void failuresCompleteFutureExceptionally() {
        Counter counter = new Counter();
        assertThrows(CompletionException.class, () -> counter.fail().join());
        // The actor continues to work after a failure
        assertEquals(1, counter.increment().join());
        counter.shutdown();
    }

    @Test
    void runAfterShutdownFailsFuture() {
        Counter counter = new Counter();
        counter.shutdown();
        counter.shutdown(); // Repeated shutdown is allowed
        CompletableFuture<Integer> result = counter.increment();
        CompletionException e = assertThrows(CompletionException.class, result::join);
        assertInstanceOf(RejectedExecutionException.class, e.getCause());
    }

    @Test
    void actorThreadsDoNotPreventExit() {
        Counter counter = new Counter();
        assertTrue(counter.isDaemon().join());
        counter.shutdown();
    }
}
