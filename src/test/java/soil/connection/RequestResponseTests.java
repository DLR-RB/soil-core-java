package soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Value;
import soil.messaging.Message;
import soil.messaging.MessageType;
import soil.storage.InMemoryStorage;
import soil.utils.RecordingConnection;
import soil.utils.TestReceiver;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for request responses and acknowledgements,
 * as specified in Messages.md ("Responses", "Acknowledgements").
 */
class RequestResponseTests {

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private static final Path PATH = Path.of("a", "b");

    // MARK: HostedStorage

    @Test
    void emptyResponseHasSingleMessageWithCountOne() {
        // "If no data is available for the request, then a single message with the requested path,
        //  no data, and a count of 1 is sent."
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.request(PATH, null, null, null, null, 42L));
        List<Message> sent = connection.awaitSent(1);
        assertEquals(1, sent.size());
        Message response = sent.getFirst();
        assertEquals(MessageType.DATA, response.type());
        assertEquals(PATH, response.path());
        assertEquals(42L, response.id());
        assertEquals(1L, response.count());
        assertTrue(response.tree().isEmpty());
        storage.shutdown();
    }

    @Test
    void responseContainsIdAndCount() {
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(new Sample(Value.of(1), t(10)), PATH).join();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.request(PATH, null, null, null, null, -7L));
        Message response = connection.awaitSent(1).getFirst();
        assertEquals(-7L, response.id());
        assertEquals(1L, response.count());
        assertEquals(Value.of(1), response.tree().newestValue());
        storage.shutdown();
    }

    @Test
    void failedRequestStillRespondsWhenIdIsSet() {
        RecordingConnection connection = new RecordingConnection();
        FailingStorage storage = new FailingStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.request(PATH, null, null, null, null, 3L));
        Message response = connection.awaitSent(1).getFirst();
        assertEquals(3L, response.id());
        assertEquals(1L, response.count());
        assertTrue(response.tree().isEmpty());
        storage.shutdown();
    }

    @Test
    void dataWithIdIsAcknowledged() {
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.tree(new SampleTree(Value.of(5), t(1)), PATH, 9L, null));
        Message ack = connection.awaitSent(1).getFirst();
        assertEquals(MessageType.DATA, ack.type());
        assertEquals(9L, ack.id());
        assertEquals(PATH, ack.path());
        assertTrue(ack.tree().isEmpty());
        // Acknowledgement is sent after the data is stored
        assertEquals(Value.of(5), storage.tree(PATH, null, null, null, null).join().newestValue());
        storage.shutdown();
    }

    @Test
    void dataWithoutSamplesIsNotAcknowledged() throws InterruptedException {
        // "A data message without any samples is never acknowledged, even if it has an id.
        //  This also applies to trees that only consist of empty nodes."
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.tree(SampleTree.empty(), PATH, 9L, null));
        connection.receive(Message.tree(new SampleTree(Map.of("c", SampleTree.empty())), PATH, 10L, null));
        connection.receive(Message.acknowledge(11L, PATH, t(1)));
        Thread.sleep(200);
        assertEquals(List.of(), connection.sent());
        storage.shutdown();
    }

    @Test
    void dataWithSamplesOnlyInChildrenIsAcknowledged() {
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        SampleTree tree = new SampleTree(Map.of("c", new SampleTree(Value.of(5), t(1))));
        connection.receive(Message.tree(tree, PATH, 9L, null));
        Message ack = connection.awaitSent(1).getFirst();
        assertEquals(9L, ack.id());
        assertEquals(PATH, ack.path());
        storage.shutdown();
    }

    @Test
    void deletionWithIdIsAcknowledged() {
        RecordingConnection connection = new RecordingConnection();
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(new Sample(Value.of(1), t(10)), PATH).join();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.delete(PATH, null, null, null, 11L));
        Message ack = connection.awaitSent(1).getFirst();
        assertEquals(11L, ack.id());
        assertEquals(PATH, ack.path());
        assertTrue(ack.tree().isEmpty());
        assertTrue(storage.tree(PATH, null, null, null, null).join().isEmpty());
        storage.shutdown();
    }

    @Test
    void failedDeletionIsNotAcknowledged() throws InterruptedException {
        RecordingConnection connection = new RecordingConnection();
        FailingStorage storage = new FailingStorage();
        HostedStorage hosted = new HostedStorage(storage, connection);

        connection.receive(Message.delete(PATH, null, null, null, 11L));
        connection.receive(Message.tree(new SampleTree(Value.of(5), t(1)), PATH, 12L, null));
        Thread.sleep(200);
        assertTrue(connection.sent().isEmpty());
        storage.shutdown();
    }

    // MARK: DataMessageSplitter

    @Test
    void splitterForwardsEmptyResponse() {
        RecordingConnection connection = new RecordingConnection();
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        splitter.send(Message.tree(SampleTree.empty(), PATH, 4L, 1L)).join();
        List<Message> sent = connection.awaitSent(1);
        assertEquals(1, sent.size());
        assertEquals(4L, sent.getFirst().id());
        assertEquals(1L, sent.getFirst().count());
        assertEquals(PATH, sent.getFirst().path());
        splitter.shutdown();
    }

    @Test
    void splitterForwardsAcknowledgement() {
        RecordingConnection connection = new RecordingConnection();
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        splitter.send(Message.acknowledge(8L, PATH, t(5))).join();
        List<Message> sent = connection.awaitSent(1);
        assertEquals(1, sent.size());
        assertEquals(8L, sent.getFirst().id());
        assertNull(sent.getFirst().count());
        assertEquals(t(5), sent.getFirst().time());
        assertTrue(sent.getFirst().tree().isEmpty());
        splitter.shutdown();
    }

    @Test
    void splitterRewritesCountOfSplitResponse() {
        RecordingConnection connection = new RecordingConnection();
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        SampleTree tree = new SampleTree(List.of(new Sample(Value.of(1), t(1)), new Sample(Value.of(2), t(2))),
                Map.of("c", new SampleTree(Value.of(3), t(3))));
        // Two messages in the original response, the second one is empty
        splitter.send(Message.tree(tree, PATH, 6L, 2L)).join();
        splitter.send(Message.tree(SampleTree.empty(), PATH, 6L, 2L)).join();
        List<Message> sent = connection.awaitSent(3);
        assertEquals(3, sent.size());
        for (Message m : sent) {
            assertEquals(6L, m.id());
            assertEquals(3L, m.count());
        }
        splitter.shutdown();
    }

    // MARK: Request completion

    private static DataRequest request(Path path, CompletableFuture<SampleTree> future) {
        return new DataRequest(path, null, null, null, null, future, new CompletableFuture<>());
    }

    @Test
    void requestCompletesByCount() {
        CompletableFuture<SampleTree> future = new CompletableFuture<>();
        RemoteDataRequests requests = new RemoteDataRequests();
        requests.add(1, request(PATH, future));

        requests.didReceive(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, 1L, 2L));
        assertFalse(future.isDone());
        requests.didReceive(Message.tree(new SampleTree(Value.of(2), t(2)), PATH, 1L, 2L));
        assertTrue(future.isDone());
        assertEquals(2, future.join().samples().size());
        assertFalse(requests.hasRequest(1));
    }

    @Test
    void requestCompletesWithIncreasingCount() {
        // "It is valid (but not advised) for count to increase with subsequent messages"
        CompletableFuture<SampleTree> future = new CompletableFuture<>();
        RemoteDataRequests requests = new RemoteDataRequests();
        requests.add(1, request(PATH, future));

        requests.didReceive(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, 1L, 1L));
        assertTrue(future.isDone());

        future = new CompletableFuture<>();
        requests.add(2, request(PATH, future));
        requests.didReceive(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, 2L, 2L));
        requests.didReceive(Message.tree(new SampleTree(Value.of(2), t(2)), PATH, 2L, 3L));
        assertFalse(future.isDone());
        requests.didReceive(Message.tree(new SampleTree(Value.of(3), t(3)), PATH, 2L, 3L));
        assertTrue(future.isDone());
    }

    @Test
    void requestCountsMessagesWithUnexpectedPath() {
        CompletableFuture<SampleTree> future = new CompletableFuture<>();
        RemoteDataRequests requests = new RemoteDataRequests();
        requests.add(1, request(PATH, future));

        requests.didReceive(Message.tree(new SampleTree(Value.of(1), t(1)), Path.of("other"), 1L, 2L));
        requests.didReceive(Message.tree(new SampleTree(Value.of(2), t(2)), PATH, 1L, 2L));
        assertTrue(future.isDone());
        // Data outside the requested path is ignored
        assertEquals(1, future.join().samples().size());
    }

    @Test
    void requestWithoutCountCompletesByTimeout() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofMillis(200));
        CompletableFuture<SampleTree> future = storage.tree(PATH, null, null, null, null);
        Message request = connection.awaitSent(1).getFirst();
        connection.receive(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, request.id(), null));
        assertFalse(future.isDone());
        SampleTree result = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(1, result.samples().size());
        storage.shutdown();
    }

    // MARK: Remote components

    @Test
    void responsesAreNotForwardedToSubscriptionReceiver() {
        RecordingConnection connection = new RecordingConnection();
        RemoteObservableStorage remote = new RemoteObservableStorage(connection, false, Duration.ofSeconds(5));
        TestReceiver receiver = new TestReceiver();
        remote.setReceiver(receiver).join();

        CompletableFuture<SampleTree> future = remote.tree(PATH, null, null, null, null);
        Message request = connection.awaitSent(1).getFirst();
        connection.receive(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, request.id(), 1L));
        assertEquals(1, future.orTimeout(5, TimeUnit.SECONDS).join().samples().size());

        // Regular data is still forwarded
        connection.receive(Message.tree(new SampleTree(Value.of(2), t(2)), PATH));
        waitForCount(receiver, 1);
        assertEquals(Value.of(2), receiver.getLast().join().tree().newestValue());
        receiver.shutdown();
    }

    @Test
    void collectorForwardsDataWithIdButWithoutCount() {
        TestReceiver receiver = new TestReceiver();
        RemoteDataCollector collector = new RemoteDataCollector(receiver, 30);
        collector.accept(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, 77L, null)).join();
        waitForCount(receiver, 1);
        assertEquals(0, collector.getNumberOfIncompleteBatches());
        collector.shutdown();
        receiver.shutdown();
    }

    @Test
    void collectorCombinesBatch() {
        TestReceiver receiver = new TestReceiver();
        RemoteDataCollector collector = new RemoteDataCollector(receiver, 30);
        collector.accept(Message.tree(new SampleTree(Value.of(1), t(1)), PATH.appending("x"), 5L, 2L)).join();
        assertEquals(1, collector.getNumberOfIncompleteBatches());
        collector.accept(Message.tree(new SampleTree(Value.of(2), t(2)), PATH.appending("y"), 5L, 2L)).join();
        waitForCount(receiver, 1);
        assertEquals(PATH, receiver.getLast().join().path());
        assertEquals(0, collector.getNumberOfIncompleteBatches());
        collector.shutdown();
        receiver.shutdown();
    }

    @Test
    void collectorDeliversIncompleteBatchAfterTimeout() {
        TestReceiver receiver = new TestReceiver();
        RemoteDataCollector collector = new RemoteDataCollector(receiver, 0.1);
        collector.accept(Message.tree(new SampleTree(Value.of(1), t(1)), PATH, 5L, 3L)).join();
        waitForCount(receiver, 1);
        assertEquals(0, collector.getNumberOfIncompleteBatches());
        collector.shutdown();
        receiver.shutdown();
    }

    private static void waitForCount(TestReceiver receiver, int count) {
        long deadline = System.currentTimeMillis() + 5000;
        while (receiver.getCount().join() < count) {
            if (System.currentTimeMillis() > deadline) {
                fail("Receiver did not get " + count + " messages");
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        assertEquals(count, receiver.getCount().join());
    }

    /** A storage where all operations fail */
    private static final class FailingStorage extends InMemoryStorage {
        private static <T> CompletableFuture<T> failed() {
            return CompletableFuture.failedFuture(new IllegalStateException("Storage failure"));
        }

        @Override
        public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
            return failed();
        }

        @Override
        public @NotNull CompletableFuture<SampleTree> tree(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
            return failed();
        }

        @Override
        public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end, @Nullable Long depth) {
            return failed();
        }
    }
}
