package de.dlr.soil.storage;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import static org.junit.jupiter.api.Assertions.*;

public class InMemoryStorageTests {

    private InMemoryStorage createStorageWithSamples(int count) {
        InMemoryStorage storage = new InMemoryStorage();

        Path root = new Path();
        for (int i = 1; i <= count; i += 1) {
            storage.accept(new Sample(Value.of(i), Instant.ofEpochMilli(i * 1000L)), root);
        }
        return storage;
    }

    @Test
    void testAddCurrentTimeToValue() throws InterruptedException, ExecutionException {
        Instant start = Instant.now();
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(Value.of(123), Path.of()).get();

        Sample stored = storage.currentSample(Path.of()).get();
        assertNotNull(stored);
        assertNotNull(stored.time());
        assertFalse(start.isAfter(stored.time()));
        assertFalse(Instant.now().isBefore(stored.time()));

        storage.shutdown();
    }

    @Test
    void testSelectNoStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(100);
        Path root = new Path();

        assertEquals(100, storage.samples(root).join().size());

        storage.shutdown();
    }

    @Test
    void testSelectExactStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000); // 1st item, excluded
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(1, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectBeforeStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(2000 - 1); // Before 2nd item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(1, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectAfterStartNoEnd() {
        InMemoryStorage storage = createStorageWithSamples(2);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000 + 1); // After 1st item
        List<Sample> samples = storage.samples(root, start, null).join();
        assertEquals(1, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectNoStartWithEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(2000); // 2nd item, included
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(2, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectNoStartBeforeEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(3000 - 1); // Before 3rd item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(2, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectNoStartAfterEnd() {
        InMemoryStorage storage = createStorageWithSamples(3);
        Path root = new Path();
        Instant end = Instant.ofEpochMilli(2000 + 1); // After 2nd item
        List<Sample> samples = storage.samples(root, null, end).join();
        assertEquals(2, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectStartAndEnd() {
        InMemoryStorage storage = createStorageWithSamples(4);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(1000); // 1st item, exclusive
        Instant end = Instant.ofEpochMilli(3000); // 3nd item, inclusive
        List<Sample> samples = storage.samples(root, start, end).join();
        assertEquals(2, samples.size());

        storage.shutdown();
    }

    @Test
    void testSelectStartAndEndReversed() {
        InMemoryStorage storage = createStorageWithSamples(4);
        Path root = new Path();
        Instant start = Instant.ofEpochMilli(4000); // 4th item, exclusive
        Instant end = Instant.ofEpochMilli(2000); // 2nd item, inclusive
        List<Sample> samples = storage.samples(root, start, end).join();
        assertEquals(2, samples.size());
        assertTrue(samples.get(0).time().isAfter(samples.get(1).time()));

        storage.shutdown();
    }

    @Test
    void testIncludeEmptyChildren() {
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(Value.of(123), Path.of("some", "child"));

        SampleTree tree = storage.tree(new Path(), null, 1L).join();
        assertEquals(1, tree.children.size());
        SampleTree child = tree.children.get("some");
        assertEquals(0, child.samples().size());
        assertEquals(0, child.children.size());

        storage.shutdown();
    }
}
