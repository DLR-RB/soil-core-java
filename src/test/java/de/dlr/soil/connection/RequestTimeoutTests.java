package de.dlr.soil.connection;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.utils.RecordingConnection;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Timeouts of requests to a remote storage.
 * Waiting for a timeout must not occupy the threads of the common pool.
 */
class RequestTimeoutTests {

    private static final Path PATH = Path.of("a");

    /** More requests than the common pool can run at the same time */
    private static final int REQUESTS = ForkJoinPool.getCommonPoolParallelism() * 4;

    private static CompletableFuture<SampleTree> request(RemoteStorage storage) {
        return storage.tree(PATH, null, null, null, null);
    }

    @Test
    void pendingRequestsDontBlockTheCommonPool() throws Exception {
        RemoteStorage storage = new RemoteStorage(new RecordingConnection(), Duration.ofSeconds(3));
        for (int i = 0; i < REQUESTS; i++) {
            request(storage);
        }
        CompletableFuture.runAsync(() -> { }).get(1, TimeUnit.SECONDS);
        storage.shutdown();
    }

    @Test
    void completedRequestsDontBlockTheCommonPool() throws Exception {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(3));
        for (int i = 0; i < REQUESTS; i++) {
            CompletableFuture<SampleTree> response = request(storage);
            long id = connection.sent().getLast().id();
            Thread.sleep(10); // The response arrives while the timeout is already waiting
            connection.receive(Message.tree(new SampleTree(Value.of(i), Instant.ofEpochSecond(i)), PATH, id, 1L));
            assertEquals(1, response.get(1, TimeUnit.SECONDS).samples().size());
        }
        CompletableFuture.runAsync(() -> { }).get(1, TimeUnit.SECONDS);
        storage.shutdown();
    }

    @Test
    void requestsTimeOutIndependently() throws Exception {
        RemoteStorage storage = new RemoteStorage(new RecordingConnection(), Duration.ofMillis(500));
        List<CompletableFuture<SampleTree>> responses = new ArrayList<>();
        for (int i = 0; i < REQUESTS * 2; i++) {
            responses.add(request(storage));
        }
        CompletableFuture.allOf(responses.toArray(CompletableFuture[]::new)).get(2, TimeUnit.SECONDS);
        for (CompletableFuture<SampleTree> response : responses) {
            assertTrue(response.join().isEmpty());
        }
        storage.shutdown();
    }

    @Test
    void timeoutIsNotReachedEarly() throws Exception {
        RemoteStorage storage = new RemoteStorage(new RecordingConnection(), Duration.ofMillis(500));
        long start = System.nanoTime();
        request(storage).get(5, TimeUnit.SECONDS);
        assertTrue(System.nanoTime() - start >= TimeUnit.MILLISECONDS.toNanos(450));
        storage.shutdown();
    }

    @Test
    void timeoutProvidesTheReceivedData() throws Exception {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofMillis(200));
        CompletableFuture<SampleTree> response = request(storage);
        long id = connection.sent().getLast().id();
        // Only one of two messages arrives
        connection.receive(Message.tree(new SampleTree(Value.of(1), Instant.ofEpochSecond(1)), PATH, id, 2L));

        assertEquals(1, response.get(5, TimeUnit.SECONDS).samples().size());
        assertFalse(storage.hasPendingRequest(id));
        storage.shutdown();
    }

    @Test
    void immediateTimeoutCompletesTheRequest() throws Exception {
        // The timeout must not be reached before the request is registered
        RemoteStorage storage = new RemoteStorage(new RecordingConnection(), Duration.ZERO);
        for (int i = 0; i < 1_000; i++) {
            request(storage).get(1, TimeUnit.SECONDS);
        }
        storage.shutdown();
    }
}
