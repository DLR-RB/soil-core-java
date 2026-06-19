package soil.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.api.Test;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;

public class InMemoryStorageTests {

    private InMemoryStorage createStorageWithSamples(int count) {
        InMemoryStorage storage = new InMemoryStorage();

        Path root = new Path();
        for (int i = 1; i <= count; i += 1) {
            storage.accept(new Sample(Value.of(i), Instant.ofEpochMilli(i * 1000)), root);
        }
        return storage;
    }

    @Test
    void testAddCurrentTimeToValue() throws InterruptedException, ExecutionException {
        Instant start = Instant.now();
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(Value.of(123), Path.of()).get();
        //List<Sample> all = storage.samples(Path.of()).get();
        //assertTrue(all.size() > 0);
        Sample stored = storage.currentSample(Path.of()).get();
        assertNotNull(stored);
        assertNotNull(stored.time());
        assertTrue(!start.isAfter(stored.time()));
        assertTrue(Instant.now().isAfter(stored.time()));
    }

    @Test
    void testSelectNoStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(100);
        Path root = new Path();

        assertEquals(storage.samples(root).join().size(), 100);
    }

    @Test
    void testSelectExactStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000); // 1st item, excluded
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(1, samples.size());
    }

    @Test
    void testSelectBeforeStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(2000 - 1); // Before 2nd item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(samples.size(), 1);
    }

    @Test
    void testSelectAfterStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000 + 1); // After 1st item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(samples.size(), 1);
    }

    @Test
    void testSelectNoStartWithEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(2000); // 2nd item, included
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(2, samples.size());
    }

    @Test
    void testSelectNoStartBeforeEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(3000 - 1); // Before 3rd item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(samples.size(), 2);
    }

    @Test
    void testSelectNoStartAfterEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(2000 + 1); // After 2nd item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(samples.size(), 2);
    }

    @Test
    void testSelectStartAndEnd() {
        InMemoryStorage storage = createStorageWithSamples(4);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000); // 1st item, exclusive
        Instant end = Instant.ofEpochMilli(3000); // 3nd item, inclusive
        List<Sample> samples = storage.samples(root, start, end).join();
        assertEquals(samples.size(), 2);
    }

    @Test
    void testSelectStartAndEndReversed() {
        InMemoryStorage storage = createStorageWithSamples(4);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(4000); // 4th item, exclusive
        Instant end = Instant.ofEpochMilli(2000); // 2nd item, inclusive
        List<Sample> samples = storage.samples(root, start, end).join();
        assertEquals(samples.size(), 2);
        assertTrue(samples.get(0).timestamp().isAfter(samples.get(1).timestamp()));
    }

    @Test
    void testIncludeEmptyChildren() {
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(Value.of(123), Path.of("some", "child"));

        SampleTree tree = storage.tree(new Path(), null, 1l).join();
        assertEquals(tree.children().size(), 1);
        SampleTree child = tree.children().get("some");
        assertEquals(child.samples().size(), 0);
        assertEquals(child.children().size(), 0);
    }
}
