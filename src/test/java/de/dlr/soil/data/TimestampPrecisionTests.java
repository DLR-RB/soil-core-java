package de.dlr.soil.data;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import de.dlr.soil.components.Storage;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.binary.BinaryEncoding;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.storage.CurrentStateStorage;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.utils.Actor;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Timestamp precision, as specified in Model.md ("Timestamp precision")
 * and Messages.md ("Continuing a query").
 * <br>
 * Note: Timestamps are compared exactly here, since Sample.equals() allows small differences.
 */
class TimestampPrecisionTests {

    static Stream<MessageEncoding> encodings() {
        return Stream.of(new JsonEncoding(), new CompactJsonEncoding(), new BinaryEncoding());
    }

    static Stream<Supplier<Storage>> storages() {
        return Stream.of(InMemoryStorage::new, CurrentStateStorage::new);
    }

    private static final Path PATH = Path.of("a");

    /** A time which can't be represented exactly by a double */
    private static final Instant FINE = Instant.ofEpochSecond(1_700_000_000L, 123_456_789);

    private static Message roundTrip(MessageEncoding encoding, Message message) throws IOException {
        return encoding.decode(encoding.encode(message));
    }

    private static void close(Storage storage) {
        if (storage instanceof Actor actor) {
            actor.shutdown();
        }
    }

    /** Random timestamps with arbitrary nanoseconds, from 1900 up to the year 2106 */
    private static List<Instant> randomTimestamps(int count) {
        Random random = new Random(42);
        List<Instant> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long seconds = random.nextLong(-2_208_988_800L, 4_294_967_296L);
            result.add(Instant.ofEpochSecond(seconds, random.nextInt(1_000_000_000)));
        }
        return result;
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void sampleTimestampsSurviveRoundTrip(MessageEncoding encoding) throws IOException {
        for (Instant time : randomTimestamps(20_000)) {
            Sample sample = new Sample(Value.of(1), time);
            Message message = Message.tree(new SampleTree(sample), PATH);
            Instant decoded = roundTrip(encoding, message).tree().samples().getFirst().timestamp();
            assertEquals(sample.timestamp(), decoded, () -> "Original time " + time);
        }
    }

    @Test
    void samplesHaveMicrosecondPrecision() {
        assertEquals(Instant.ofEpochSecond(1_700_000_000L, 123_457_000), new Sample(Value.of(1), FINE).timestamp());
        // Rounding must not exceed the range of Instant
        assertNotNull(new Sample(Value.of(1), Instant.MAX).timestamp());
        assertNotNull(new Sample(Value.of(1), Instant.MIN).timestamp());
        Instant current = new Sample(Value.of(1)).withTimeSet().timestamp();
        assertNotNull(current);
        assertEquals(current.truncatedTo(ChronoUnit.MICROS), current);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void localIntervalBoundsUseTheSamePrecision(Supplier<Storage> factory) {
        // "Timestamps are compared with the precision of the component"
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), FINE), PATH).join();

        assertEquals(1, storage.tree(PATH, null, FINE, null, null).join().samples().size());
        assertEquals(0, storage.tree(PATH, FINE, null, null, null).join().samples().size());

        storage.delete(PATH, FINE, null, null).join(); // start is exclusive
        assertEquals(1, storage.tree(PATH, null, null, null, null).join().samples().size());
        storage.delete(PATH, null, FINE, null).join(); // end is inclusive
        assertEquals(0, storage.tree(PATH, null, null, null, null).join().samples().size());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void extremeBoundsAreAccepted(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), FINE), PATH).join();
        assertEquals(1, storage.tree(PATH, Instant.MIN, Instant.MAX, null, null).join().samples().size());
        storage.delete(PATH, Instant.MIN, Instant.MAX, null).join();
        assertEquals(0, storage.tree(PATH, null, null, null, null).join().samples().size());
        close(storage);
    }

    /**
     * Request one sample at a time, with all requests and responses passing through an encoding.
     */
    private static List<Long> page(MessageEncoding encoding, Storage storage, boolean ascending) throws IOException {
        List<Long> values = new ArrayList<>();
        // Without a start, the samples would be returned in descending order
        Instant time = ascending ? Instant.MIN : null;
        Instant end = ascending ? null : Instant.ofEpochSecond(1_800_000_000L);
        for (int i = 0; i < 1_000; i++) {
            Message request = roundTrip(encoding, Message.request(PATH, time, end, 1L, 0L, 1L));
            SampleTree tree = storage.tree(request.path(), request.time(), request.end(), request.depth(), request.count()).join();
            SampleTree response = roundTrip(encoding, Message.tree(tree, PATH, 1L, 1L)).tree();
            if (response.samples().isEmpty()) {
                return values;
            }
            Sample sample = response.samples().getFirst();
            values.add(sample.value().as(Long.class));
            time = sample.timestamp();
            if (!ascending) {
                end = Instant.EPOCH; // A date before all samples
            }
        }
        return fail("Paging didn't finish");
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void continuedQueriesReturnEachSampleOnce(MessageEncoding encoding) throws IOException {
        InMemoryStorage storage = new InMemoryStorage();
        Random random = new Random(7);
        List<Long> expected = new ArrayList<>();
        long nanos = 0;
        for (long i = 0; i < 300; i++) {
            nanos += 2_000 + random.nextInt(1_000_000);
            storage.accept(new Sample(Value.of(i), FINE.plusNanos(nanos)), PATH).join();
            expected.add(i);
        }
        assertEquals(expected, page(encoding, storage, true));
        assertEquals(expected.reversed(), page(encoding, storage, false));
        storage.shutdown();
    }
}
