package soil.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;

public class InMemoryStorageTests {

    private InMemoryStorage createStorageWithSamples() {
        InMemoryStorage storage = new InMemoryStorage();

        Path root = new Path();
        for (int i = 1; i <= 100; i += 1) {
            storage.receive(new Sample(Value.of(i), Instant.ofEpochMilli(i * 1000)), root);
        }
        return storage;
    }

    @Test
    void testSelectNoStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();

        assertEquals(storage.samples(root).join().size(), 100);
    }

    @Test
    void testSelectExactStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(20000); // 20th item, excluded
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(samples.size(), 80);
    }

    @Test
    void testSelectBeforeStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(20000 - 1); // Before 20th item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(samples.size(), 81);
    }

    @Test
    void testSelectAfterStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(20000 + 1); // After 20th item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(samples.size(), 80);
    }

    @Test
    void testSelectNoStartWithEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(80000); // 80th item, included
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(samples.size(), 80);
    }

    @Test
    void testSelectNoStartBeforeEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(80000 - 1); // Before 80th item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(samples.size(), 79);
    }

    @Test
    void testSelectNoStartAfterEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(80000 + 1); // After 80th item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(samples.size(), 80);
    }

    @Test
    void testSelectStartAndEnd() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(20000); // 20th item, exclusive
        Instant end = Instant.ofEpochMilli(80000); // 80th item, inclusive
        List<Sample> samples = storage.samples(root, start, end).join();
        assertEquals(samples.size(), 60);
    }

    @Test
    void testSelectStartAndEndReversed() {
        InMemoryStorage storage = createStorageWithSamples();
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(20000); // 20th item, exclusive
        Instant end = Instant.ofEpochMilli(80000); // 80th item, inclusive
        List<Sample> samples = storage.samples(root, end, start).join();
        assertEquals(samples.size(), 60);
    }
}
