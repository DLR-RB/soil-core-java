package soil.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import soil.components.Storage;
import soil.connection.DataRequest;
import soil.connection.IncompleteReceivedTree;
import soil.encoding.binary.BinaryEncoding;
import soil.encoding.json.CompactJsonEncoding;
import soil.encoding.json.JsonEncoding;
import soil.messaging.Message;
import soil.storage.CurrentStateStorage;
import soil.storage.InMemoryStorage;
import soil.utils.Actor;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unique timestamps, as specified in Model.md ("Unique timestamps"):
 * A node holds at most one sample for each timestamp, and the last one in a message wins.
 */
class UniqueTimestampTests {

    static Stream<Supplier<Storage>> storages() {
        return Stream.of(InMemoryStorage::new, CurrentStateStorage::new);
    }

    private static final Path PATH = Path.of("a");

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private static Sample s(long value, Instant time) {
        return new Sample(Value.of(value), time);
    }

    private static List<Sample> stored(Storage storage, Path path) {
        // Without a start, the newest sample is first, so start before all samples to get them in ascending order
        return storage.tree(path, Instant.MIN, null, null, null).join().samples();
    }

    private static List<Object> values(List<Sample> samples) {
        return samples.stream().map(sample -> sample.value().rawValue()).toList();
    }

    private static void close(Storage storage) {
        if (storage instanceof Actor actor) {
            actor.shutdown();
        }
    }

    // MARK: Storage

    @ParameterizedTest
    @MethodSource("storages")
    void newSampleReplacesSampleWithSameTimestamp(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(s(1, t(10)), PATH).join();
        storage.accept(s(2, t(10)), PATH).join();
        assertEquals(List.of(2L), values(stored(storage, PATH)));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void timestampsAreComparedWithComponentPrecision(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(s(1, Instant.ofEpochSecond(10, 100)), PATH).join();
        storage.accept(s(2, Instant.ofEpochSecond(10, 200)), PATH).join();
        assertEquals(List.of(2L), values(stored(storage, PATH)));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void lastSampleOfEachNodeWins(Supplier<Storage> factory) {
        Storage storage = factory.get();
        SampleTree child = new SampleTree(List.of(s(3, t(10)), s(4, t(10))));
        SampleTree tree = new SampleTree(List.of(s(1, t(10)), s(2, t(10))), Map.of("b", child));
        storage.accept(tree, PATH).join();
        assertEquals(List.of(2L), values(stored(storage, PATH).subList(0, 1)));
        assertEquals(1, stored(storage, PATH).size());
        assertEquals(List.of(4L), values(stored(storage, PATH.appending("b"))));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void lastSampleWithoutTimestampWins(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(List.of(s(1, null), s(2, null), s(3, null)), PATH).join();
        assertEquals(List.of(3L), values(stored(storage, PATH)));
        close(storage);
    }

    @Test
    void replacementKeepsSamplesSorted() {
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(List.of(s(1, t(10)), s(2, t(30)), s(3, t(20))), PATH).join();
        storage.accept(List.of(s(4, t(20)), s(5, t(5)), s(6, t(30))), PATH).join();
        assertEquals(List.of(5L, 1L, 4L, 6L), values(stored(storage, PATH)));
        storage.shutdown();
    }

    // MARK: Decoding

    private static Message decodeJson(String json) throws IOException {
        return new JsonEncoding().decode(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void jsonSamplesEntryOverwritesValue() throws IOException {
        // The value field counts as the first sample, regardless of its position in the object
        Message message = decodeJson("""
                {"samples": [{"value": 2, "type": "integer", "time": 10}],
                 "value": 1, "type": "integer", "time": 10,
                 "children": {"b": {
                    "value": 3, "type": "integer",
                    "samples": [{"value": 4, "type": "integer"}]}}}
                """);
        assertEquals(List.of(2L), values(message.tree().samples()));
        assertEquals(List.of(4L), values(message.tree().getChild("b").samples()));
    }

    @Test
    void jsonLastEntryOfSamplesWins() throws IOException {
        Message message = decodeJson("""
                {"samples": [
                    {"value": 1, "type": "integer", "time": 10},
                    {"value": 2, "type": "integer", "time": 20},
                    {"value": 3, "type": "integer", "time": 10},
                    {"value": 4, "type": "integer"},
                    {"value": 5, "type": "integer"}]}
                """);
        assertEquals(List.of(2L, 3L, 5L), values(message.tree().samples()));
    }

    @Test
    void compactJsonLastSampleWins() throws IOException {
        CompactJsonEncoding encoding = new CompactJsonEncoding();
        SampleTree tree = new SampleTree(List.of(s(1, t(10)), s(2, t(10))));
        Message decoded = encoding.decode(encoding.encode(Message.tree(tree, PATH)));
        assertEquals(List.of(2L), values(decoded.tree().samples()));
    }

    @Test
    void binaryLastSampleWins() throws IOException {
        BinaryEncoding encoding = new BinaryEncoding();
        SampleTree child = new SampleTree(List.of(s(3, null), s(4, null)));
        SampleTree tree = new SampleTree(List.of(s(1, t(10)), s(2, t(10))), Map.of("b", child));
        Message decoded = encoding.decode(encoding.encode(Message.tree(tree, PATH)));
        assertEquals(List.of(2L), values(decoded.tree().samples()));
        assertEquals(List.of(4L), values(decoded.tree().getChild("b").samples()));
    }

    // MARK: Combined messages

    @Test
    void responsesAreCombinedWithUniqueTimestamps() {
        CompletableFuture<SampleTree> result = new CompletableFuture<>();
        DataRequest request = new DataRequest(PATH, null, null, null, null, result, new CompletableFuture<>());
        request.update(Message.tree(new SampleTree(s(1, t(10))), PATH, 1L, 2L));
        request.update(Message.tree(new SampleTree(s(2, t(10))), PATH, 1L, 2L));
        request.finish();
        assertEquals(List.of(2L), values(result.join().samples()));
    }

    @Test
    void groupsAreCombinedWithUniqueTimestamps() {
        CompletableFuture<SampleTree> result = new CompletableFuture<>();
        IncompleteReceivedTree group = new IncompleteReceivedTree(new CompletableFuture<>(),
                (tree, path) -> result.complete(tree));
        group.update(Message.tree(new SampleTree(s(1, t(10))), PATH, 1L, 2L));
        group.update(Message.tree(new SampleTree(s(2, t(10))), PATH, 1L, 2L));
        group.finish();
        assertEquals(List.of(2L), values(result.join().samples()));
    }
}
