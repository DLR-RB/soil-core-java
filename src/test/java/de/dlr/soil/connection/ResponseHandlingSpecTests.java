package de.dlr.soil.connection;

import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.utils.RecordingConnection;
import de.dlr.soil.utils.TestReceiver;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * How a requester handles responses, as specified in Messages.md ("Responses", "Handling responses").
 */
class ResponseHandlingSpecTests {

    private static final Path PATH = Path.of("a", "b");

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private static Message response(SampleTree tree, Path path, long id, Long count) {
        return Message.tree(tree, path, id, count);
    }

    private static SampleTree sample(int value, long time) {
        return new SampleTree(Value.of(value), t(time));
    }

    private static void assertReceiverStaysEmpty(TestReceiver receiver) throws InterruptedException {
        Thread.sleep(300);
        assertEquals(0, receiver.getCount().join(), "Dropped data must not reach the receiver");
    }

    // MARK: Collecting

    @Test
    void messagesWithDifferentPathsAreCollectedIntoOneTree() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(5));
        CompletableFuture<SampleTree> future = storage.tree(PATH, null, null, null, null);
        long id = connection.awaitSent(1).getFirst().id();

        connection.receive(response(sample(1, 10), PATH.appending("x"), id, 2L));
        connection.receive(response(sample(2, 10), PATH.appending("y"), id, 2L));

        SampleTree tree = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(Value.of(1), tree.getChild("x").newestValue());
        assertEquals(Value.of(2), tree.getChild("y").newestValue());
        storage.shutdown();
    }

    @Test
    void responseDataThatWasNotRequestedIsFiltered() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(5));
        CompletableFuture<SampleTree> future = storage.tree(PATH, t(15), t(35), 0L, null);
        long id = connection.awaitSent(1).getFirst().id();

        SampleTree tree = new SampleTree(List.of(
                new Sample(Value.of(1), t(10)),
                new Sample(Value.of(2), t(20)),
                new Sample(Value.of(3), t(30)),
                new Sample(Value.of(4), t(40))),
                Map.of("child", sample(5, 20)));
        connection.receive(response(tree, PATH, id, 1L));

        SampleTree result = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(List.of(new Sample(Value.of(2), t(20)), new Sample(Value.of(3), t(30))), result.samples());
        assertNull(result.getChild("child"), "Depth 0 was requested");
        storage.shutdown();
    }

    @Test
    void responseToCountZeroKeepsNodesWithoutSamples() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(5));
        CompletableFuture<SampleTree> future = storage.tree(PATH, null, null, null, 0L);
        Message request = connection.awaitSent(1).getFirst();
        assertEquals(0L, request.count());

        SampleTree structure = new SampleTree(Map.of("c", new SampleTree(Map.of("d", SampleTree.empty()))));
        connection.receive(response(structure, PATH, request.id(), 1L));

        SampleTree result = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertNotNull(result.existingTree(Path.of("c", "d")), "Nodes without samples must be kept");
        assertEquals(0, result.numberOfNodesWithSamples());
        storage.shutdown();
    }

    @Test
    void emptyResponseCompletesRequestWithEmptyTree() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(5));
        CompletableFuture<SampleTree> future = storage.tree(PATH, null, null, null, null);
        long id = connection.awaitSent(1).getFirst().id();

        connection.receive(response(SampleTree.empty(), PATH, id, 1L));
        assertTrue(future.orTimeout(5, TimeUnit.SECONDS).join().isEmpty());
        storage.shutdown();
    }

    @Test
    void incompleteResponseIsDeliveredAfterTimeout() {
        // "If the response is incomplete (e.g. because of a timeout), then the data received so far is delivered."
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofMillis(200));
        CompletableFuture<SampleTree> future = storage.tree(PATH, null, null, null, null);
        long id = connection.awaitSent(1).getFirst().id();

        connection.receive(response(sample(1, 10), PATH, id, 3L));
        SampleTree result = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(List.of(new Sample(Value.of(1), t(10))), result.samples());
        storage.shutdown();
    }

    @Test
    void requestsOfOneConnectionHaveDifferentIds() {
        RecordingConnection connection = new RecordingConnection();
        RemoteStorage storage = new RemoteStorage(connection, Duration.ofSeconds(5));
        storage.tree(PATH, null, null, null, null);
        storage.tree(PATH, null, null, null, null);
        storage.tree(Path.of("other"), null, null, null, null);
        List<Message> sent = connection.awaitSent(3);
        assertEquals(3, sent.stream().map(Message::id).distinct().count());
        storage.shutdown();
    }

    // MARK: Dropped messages

    @Test
    void dataWithUnknownIdIsDropped() throws InterruptedException {
        RemoteDataRequests requests = new RemoteDataRequests();
        TestReceiver receiver = new TestReceiver();
        requests.setReceiver(receiver).join();

        // Without count
        requests.didReceive(response(sample(1, 10), PATH, 99L, null));
        // With count
        requests.didReceive(response(sample(2, 10), PATH, 98L, 2L));
        assertReceiverStaysEmpty(receiver);
        requests.shutdown();
        receiver.shutdown();
    }

    @Test
    void dataWithoutIdIsStillForwardedToReceiver() throws InterruptedException {
        RemoteDataRequests requests = new RemoteDataRequests();
        TestReceiver receiver = new TestReceiver();
        requests.setReceiver(receiver).join();

        requests.didReceive(Message.tree(sample(1, 10), PATH));
        long deadline = System.currentTimeMillis() + 5000;
        while (receiver.getCount().join() < 1 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertEquals(1, receiver.getCount().join());
        requests.shutdown();
        receiver.shutdown();
    }

    @Test
    void lateResponseAfterTimeoutIsDropped() throws InterruptedException {
        RecordingConnection connection = new RecordingConnection();
        RemoteObservableStorage remote = new RemoteObservableStorage(connection, false, Duration.ofMillis(100));
        TestReceiver receiver = new TestReceiver();
        remote.setReceiver(receiver).join();

        CompletableFuture<SampleTree> future = remote.tree(PATH, null, null, null, null);
        long id = connection.awaitSent(1).getFirst().id();
        // The request times out without any response
        assertTrue(future.orTimeout(5, TimeUnit.SECONDS).join().isEmpty());

        connection.receive(response(sample(1, 10), PATH, id, 1L));
        assertReceiverStaysEmpty(receiver);
        receiver.shutdown();
    }

    @Test
    void messageBeyondTheResponseCountIsDropped() throws InterruptedException {
        RecordingConnection connection = new RecordingConnection();
        RemoteObservableStorage remote = new RemoteObservableStorage(connection, false, Duration.ofSeconds(5));
        TestReceiver receiver = new TestReceiver();
        remote.setReceiver(receiver).join();

        CompletableFuture<SampleTree> future = remote.tree(PATH, null, null, null, null);
        long id = connection.awaitSent(1).getFirst().id();
        connection.receive(response(sample(1, 10), PATH, id, 1L));
        SampleTree result = future.orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(1, result.samples().size());

        // The responder sent more messages than it announced
        connection.receive(response(sample(2, 20), PATH, id, 1L));
        assertReceiverStaysEmpty(receiver);
        assertEquals(1, result.samples().size());
        receiver.shutdown();
    }
}
