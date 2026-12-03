package de.dlr.soil.connection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.utils.RecordingConnection;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Message handling of a hosted storage, as specified in Messages.md
 * ("Responses", "Data deletion message", "No acknowledgements").
 */
class HostedStorageSpecTests {

    private static final Path PATH = Path.of("a", "b");

    private RecordingConnection connection;
    private InMemoryStorage storage;

    @BeforeEach
    void setUp() {
        connection = new RecordingConnection();
        storage = new InMemoryStorage();
        new HostedStorage(storage, connection);
    }

    @AfterEach
    void tearDown() {
        storage.shutdown();
    }

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    /** Fill the path with the values 1 to 5 at t=10, 20, 30, 40, 50 */
    private void fill(Path path) {
        for (int i = 1; i <= 5; i++) {
            storage.accept(new Sample(Value.of(i), t(i * 10L)), path).join();
        }
    }

    private List<Long> stored(Path path) {
        List<Long> result = new ArrayList<>();
        for (Sample sample : storage.tree(path, null, null, 0L, null).join().samples()) {
            result.add(((Value.IntegerValue) sample.value()).value());
        }
        // The order of the samples depends on the request, so compare them in ascending order
        Collections.sort(result);
        return result;
    }

    private static Message deletion(Path path, Instant start, Instant end, Long count, Long depth, Long id) {
        return new Message(MessageType.DELETION_REQUEST, path, SampleTree.empty(), start, count, depth, end, id);
    }

    private void eventually(BooleanSupplier condition, String description) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Condition not reached: " + description);
            }
            Thread.sleep(10);
        }
    }

    // MARK: Responses

    @Test
    void emptyResponseWithoutIdHasCountOne() {
        // "If no data is available for the request [...] a single message with the requested path,
        //  no data, and a count of 1 is sent. This is also the case if the request has no id."
        connection.receive(Message.request(PATH));
        List<Message> sent = connection.awaitSent(1);
        assertEquals(1, sent.size());
        Message response = sent.getFirst();
        assertEquals(MessageType.DATA, response.type());
        assertEquals(PATH, response.path());
        assertNull(response.id());
        assertEquals(1L, response.count());
        assertTrue(response.tree().isEmpty());
    }

    @Test
    void requestWithoutIdGetsOnlyOneEmptyResponse() throws InterruptedException {
        connection.receive(Message.request(PATH));
        connection.awaitSent(1);
        Thread.sleep(200);
        assertEquals(1, connection.sent().size());
    }

    @Test
    void currentValueIsRequestedWithCountOneAndNoInterval() {
        fill(PATH);
        connection.receive(Message.request(PATH, null, null, 1L, null, 5L));
        List<Message> sent = connection.awaitSent(1);
        assertEquals(1, sent.size());
        assertEquals(5L, sent.getFirst().id());
        assertEquals(List.of(new Sample(Value.of(5), t(50))), sent.getFirst().samples());
    }

    @Test
    void currentValuesOfSubtreeAreRequestedWithCountOne() {
        fill(PATH.appending("x"));
        fill(PATH.appending("y"));
        connection.receive(Message.request(PATH, null, null, 1L, null, 5L));
        Message first = connection.awaitSent(1).getFirst();
        assertNotNull(first.count());
        // The response may be split into several messages
        Map<Path, List<Sample>> samples = new HashMap<>();
        for (Message message : connection.awaitSent(first.count().intValue())) {
            assertEquals(5L, message.id());
            collect(message.tree(), message.path(), samples);
        }
        assertEquals(List.of(new Sample(Value.of(5), t(50))), samples.get(PATH.appending("x")));
        assertEquals(List.of(new Sample(Value.of(5), t(50))), samples.get(PATH.appending("y")));
    }

    private static void collect(SampleTree tree, Path path, Map<Path, List<Sample>> result) {
        if (!tree.samples().isEmpty()) {
            result.computeIfAbsent(path, p -> new ArrayList<>()).addAll(tree.samples());
        }
        for (Map.Entry<String, SampleTree> child : tree.children.entrySet()) {
            collect(child.getValue(), path.appending(child.getKey()), result);
        }
    }

    @Test
    void requestWithCountZeroRespondsWithNodesWithoutSamples() {
        storage.accept(new Sample(Value.of(1), t(10)), PATH.appending("c")).join();
        connection.receive(Message.request(PATH, null, null, 0L, null, 8L));
        List<Message> sent = connection.awaitSent(1);
        Message response = sent.getFirst();
        assertEquals(8L, response.id());
        assertEquals(0, response.tree().numberOfNodesWithSamples());
        assertNotNull(response.tree().getChild("c"), "The existing node c must be part of the response");
    }

    // MARK: No acknowledgements

    @Test
    void dataWithIdIsNotAnswered() throws InterruptedException {
        connection.receive(Message.tree(new SampleTree(Value.of(5), t(1)), PATH, 9L, null));
        eventually(() -> storage.tree(PATH, null, null, 0L, null).join().numberOfNodesWithSamples() == 1, "data stored");
        Thread.sleep(200);
        assertEquals(List.of(), connection.sent());
    }

    @Test
    void dataWithoutIdIsNotAnswered() throws InterruptedException {
        connection.receive(Message.tree(new SampleTree(Value.of(5), t(1)), PATH));
        eventually(() -> storage.tree(PATH, null, null, 0L, null).join().numberOfNodesWithSamples() == 1, "data stored");
        Thread.sleep(200);
        assertEquals(List.of(), connection.sent());
    }

    @Test
    void deletionIsNotAnswered() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, null, null, null, null, null));
        eventually(() -> stored(PATH).isEmpty(), "samples deleted");
        Thread.sleep(200);
        assertEquals(List.of(), connection.sent());
    }

    @Test
    void deletionWithIdIsNotAnswered() throws InterruptedException {
        // Only requests have responses, an id of a deletion has no effect
        fill(PATH);
        connection.receive(deletion(PATH, null, null, null, null, 11L));
        eventually(() -> stored(PATH).isEmpty(), "samples deleted");
        Thread.sleep(200);
        assertEquals(List.of(), connection.sent());
    }

    // MARK: Deletion with count

    @Test
    void deletionWithCountOneDeletesNewestSample() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, null, null, 1L, null, null));
        eventually(() -> stored(PATH).size() == 4, "one sample deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 3L, 4L), stored(PATH));
    }

    @Test
    void deletionWithCountTwoDeletesTwoNewestSamples() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, null, null, 2L, null, null));
        eventually(() -> stored(PATH).size() == 3, "two samples deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 3L), stored(PATH));
    }

    @Test
    void deletionWithCountAndStartDeletesOldestSamplesAfterStart() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, t(20), null, 2L, null, null));
        eventually(() -> stored(PATH).size() == 3, "two samples deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 5L), stored(PATH));
    }

    @Test
    void deletionWithCountAndEndDeletesNewestSamplesUpToEnd() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, null, t(40), 2L, null, null));
        eventually(() -> stored(PATH).size() == 3, "two samples deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 5L), stored(PATH));
    }

    @Test
    void deletionWithCountInAscendingIntervalDeletesOldestSamples() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, t(10), t(50), 2L, null, null));
        eventually(() -> stored(PATH).size() == 3, "two samples deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 4L, 5L), stored(PATH));
    }

    @Test
    void deletionWithCountInDescendingIntervalDeletesNewestSamples() throws InterruptedException {
        fill(PATH);
        // end <= t < time: the samples at t=20, 30, 40, newest first
        connection.receive(deletion(PATH, t(50), t(20), 2L, null, null));
        eventually(() -> stored(PATH).size() == 3, "two samples deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 5L), stored(PATH));
    }

    @Test
    void deletionWithCountZeroDeletesNothing() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, null, null, 0L, null, null));
        Thread.sleep(300);
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), stored(PATH));
    }

    @Test
    void deletionCountAppliesToEachNode() throws InterruptedException {
        Path x = PATH.appending("x");
        Path y = PATH.appending("y");
        fill(PATH);
        fill(x);
        fill(y);
        connection.receive(deletion(PATH, null, null, 1L, null, null));
        eventually(() -> stored(y).size() == 4, "one sample deleted per node");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 3L, 4L), stored(PATH));
        assertEquals(List.of(1L, 2L, 3L, 4L), stored(x));
        assertEquals(List.of(1L, 2L, 3L, 4L), stored(y));
    }

    @Test
    void deletionCountRespectsDepth() throws InterruptedException {
        Path x = PATH.appending("x");
        fill(PATH);
        fill(x);
        connection.receive(deletion(PATH, null, null, 1L, 0L, null));
        eventually(() -> stored(PATH).size() == 4, "one sample deleted");
        Thread.sleep(100);
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), stored(x));
    }

    @Test
    void deletionWithoutCountDeletesAllMatchingSamples() throws InterruptedException {
        fill(PATH);
        connection.receive(deletion(PATH, t(20), null, null, null, null));
        eventually(() -> stored(PATH).size() == 2, "samples deleted");
        assertEquals(List.of(1L, 2L), stored(PATH));
    }
}
