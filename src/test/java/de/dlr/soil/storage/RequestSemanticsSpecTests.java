package de.dlr.soil.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.utils.Actor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Request semantics of Messages.md ("Range intervals and limiting"):
 * <ul>
 *   <li>Without {@code time} and {@code end}, samples are returned newest first,
 *       so that {@code count = 1} requests the current value.</li>
 *   <li>With {@code count = 0}, only the existing nodes are returned, without samples.</li>
 * </ul>
 * Model.md ("Sample Tree"): Nodes may exist without samples.
 */
class RequestSemanticsSpecTests {

    static Stream<Supplier<Storage>> storages() {
        return Stream.of(InMemoryStorage::new, CurrentStateStorage::new);
    }

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private static List<Long> values(List<Sample> samples) {
        List<Long> result = new ArrayList<>();
        for (Sample s : samples) {
            result.add(((Value.IntegerValue) s.value()).value());
        }
        return result;
    }

    /** A node with samples at t=10, 20, 30, 40, 50 holding the values 1 to 5 */
    private static SampleTree fiveSamples() {
        SampleTree tree = new SampleTree();
        for (int i = 1; i <= 5; i++) {
            tree.append(new Sample(Value.of(i), t(i * 10L)));
        }
        return tree;
    }

    // MARK: Order without bounds

    @Test
    void samplesWithoutBoundsAreNewestFirst() {
        assertEquals(List.of(5L, 4L, 3L, 2L, 1L), values(fiveSamples().samples(null, null, null)));
    }

    @Test
    void countWithoutBoundsTakesNewest() {
        assertEquals(List.of(5L, 4L), values(fiveSamples().samples(null, null, 2L)));
    }

    @Test
    void currentValueIsRequestedWithCountOne() {
        assertEquals(List.of(5L), values(fiveSamples().samples(null, null, 1L)));
    }

    @Test
    void sampleWithoutTimestampIsNewestAndFirstInDescendingOrder() {
        SampleTree tree = fiveSamples();
        tree.append(new Sample(Value.of(9), null));
        assertEquals(List.of(9L, 5L), values(tree.samples(null, null, 2L)));
    }

    @Test
    void orderWithStartIsUnchanged() {
        assertEquals(List.of(3L, 4L, 5L), values(fiveSamples().samples(t(20), null, null)));
        assertEquals(List.of(2L, 3L), values(fiveSamples().samples(t(10), null, 2L)));
    }

    @Test
    void descendingQueryCanBeContinuedFromOldestReceivedSample() {
        // "Descending: time = timestamp of the oldest received sample, end = a date before all samples"
        SampleTree tree = fiveSamples();
        List<Long> all = new ArrayList<>();
        Instant start = null;
        Instant end = null;
        for (int i = 0; i < 5; i++) {
            List<Sample> page = tree.samples(start, end, 2L);
            if (page.isEmpty()) {
                break;
            }
            all.addAll(values(page));
            start = page.getLast().timestamp();
            end = Instant.ofEpochSecond(-1_000_000);
        }
        assertEquals(List.of(5L, 4L, 3L, 2L, 1L), all);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void storageReturnsCurrentValueWithCountOne(Supplier<Storage> factory) {
        Storage storage = factory.get();
        Path path = Path.of("a");
        storage.accept(new Sample(Value.of(1), t(10)), path).join();
        storage.accept(new Sample(Value.of(2), t(30)), path).join();
        storage.accept(new Sample(Value.of(3), t(20)), path).join();

        List<Sample> samples = storage.tree(path, null, null, 0L, 1L).join().samples();
        assertEquals(List.of(2L), values(samples));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void storageReturnsCurrentValuesOfSubtreeWithCountOne(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a", "b")).join();
        storage.accept(new Sample(Value.of(2), t(20)), Path.of("a", "b")).join();
        storage.accept(new Sample(Value.of(3), t(10)), Path.of("a", "c")).join();
        storage.accept(new Sample(Value.of(4), t(20)), Path.of("a", "c")).join();

        SampleTree tree = storage.tree(Path.of("a"), null, null, null, 1L).join();
        assertEquals(List.of(2L), values(tree.getChild("b").samples()));
        assertEquals(List.of(4L), values(tree.getChild("c").samples()));
        close(storage);
    }

    // MARK: Nodes without samples

    @ParameterizedTest
    @MethodSource("storages")
    void countZeroReturnsExistingNodesWithoutSamples(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a", "b", "c")).join();
        storage.accept(new Sample(Value.of(2), t(10)), Path.of("a", "d")).join();

        SampleTree tree = storage.tree(Path.of("a"), null, null, null, 0L).join();
        assertEquals(0, tree.numberOfNodesWithSamples());
        assertNotNull(tree.existingTree(Path.of("b", "c")), "Node a.b.c must be returned");
        assertNotNull(tree.existingTree(Path.of("d")), "Node a.d must be returned");
        assertTrue(tree.existingTree(Path.of("b", "c")).samples().isEmpty());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void countZeroRespectsDepth(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a", "b", "c")).join();

        SampleTree tree = storage.tree(Path.of("a"), null, null, 1L, 0L).join();
        assertNotNull(tree.existingTree(Path.of("b")));
        assertNull(tree.existingTree(Path.of("b", "c")));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void countZeroForMissingPathHasNoNodes(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a")).join();

        SampleTree tree = storage.tree(Path.of("x"), null, null, null, 0L).join();
        assertTrue(tree.isEmpty());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void countZeroReturnsNoSamples(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a")).join();

        assertTrue(storage.tree(Path.of("a"), null, null, 0L, 0L).join().samples().isEmpty());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void nodeWithoutSamplesCanExistAfterDeletion(Supplier<Storage> factory) {
        // "Components may choose whether to drop empty leaf nodes", but parents of nodes with samples stay
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a", "b")).join();
        storage.accept(new Sample(Value.of(2), t(10)), Path.of("a", "b", "c")).join();
        storage.delete(Path.of("a", "b"), null, null, 0L).join();

        SampleTree tree = storage.tree(Path.of("a"), null, null, null, 0L).join();
        assertNotNull(tree.existingTree(Path.of("b", "c")));
        assertNotNull(tree.existingTree(Path.of("b")), "Node a.b is the parent of a.b.c");
        assertTrue(storage.tree(Path.of("a", "b"), null, null, 0L, null).join().samples().isEmpty());
        close(storage);
    }

    private static void close(Storage storage) {
        if (storage instanceof Actor actor) {
            actor.shutdown();
        }
    }
}
