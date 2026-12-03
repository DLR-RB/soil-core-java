package de.dlr.soil.storage;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.utils.Actor;

import java.time.Instant;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Request and deletion behavior shared by all storages,
 * as specified in Messages.md ("Data request message", "Data deletion message").
 */
class StorageContractTests {

    static Stream<Supplier<Storage>> storages() {
        return Stream.of(InMemoryStorage::new, CurrentStateStorage::new);
    }

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    /** Storage with one sample (at t=30) at each of a, a.b, a.b.c */
    private static Storage filled(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(30)), Path.of("a")).join();
        storage.accept(new Sample(Value.of(2), t(30)), Path.of("a", "b")).join();
        storage.accept(new Sample(Value.of(3), t(30)), Path.of("a", "b", "c")).join();
        return storage;
    }

    private static int nodesWithSamples(Storage storage, Path path) {
        return storage.tree(path, null, null, null, null).join().numberOfNodesWithSamples();
    }

    private static void close(Storage storage) {
        if (storage instanceof Actor actor) {
            actor.shutdown();
        }
    }

    // MARK: Requests

    @ParameterizedTest
    @MethodSource("storages")
    void requestDepth(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        Path a = Path.of("a");
        assertEquals(1, storage.tree(a, null, null, 0L, null).join().numberOfNodesWithSamples());
        assertEquals(2, storage.tree(a, null, null, 1L, null).join().numberOfNodesWithSamples());
        assertEquals(3, storage.tree(a, null, null, null, null).join().numberOfNodesWithSamples());
        assertEquals(1, storage.tree(a, null, null, -1L, null).join().numberOfNodesWithSamples());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void requestRootPath(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        assertEquals(3, nodesWithSamples(storage, Path.of()));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void requestMissingPathIsEmpty(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        assertTrue(storage.tree(Path.of("x"), null, null, null, null).join().isEmpty());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void requestInterval(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        Path c = Path.of("a", "b", "c");
        assertEquals(1, storage.tree(c, t(20), t(30), null, null).join().samples().size());
        assertEquals(0, storage.tree(c, t(30), t(40), null, null).join().samples().size());
        assertEquals(1, storage.tree(c, t(40), t(30), null, null).join().samples().size());
        assertEquals(0, storage.tree(c, t(30), t(20), null, null).join().samples().size());
        assertEquals(0, storage.tree(c, t(30), t(30), null, null).join().samples().size());
        assertEquals(1, storage.tree(c, null, t(30), 1L, null).join().samples().size());
        assertEquals(0, storage.tree(c, null, null, null, 0L).join().samples().size());
        close(storage);
    }

    // MARK: Deletion

    @ParameterizedTest
    @MethodSource("storages")
    void deleteDepthZero(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        storage.delete(Path.of("a"), null, null, 0L).join();
        assertEquals(2, nodesWithSamples(storage, Path.of()));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void deleteDepthOne(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        storage.delete(Path.of("a"), null, null, 1L).join();
        assertEquals(1, nodesWithSamples(storage, Path.of()));
        assertEquals(1, nodesWithSamples(storage, Path.of("a", "b", "c")));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void deleteNegativeDepthIsTreatedAsZero(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        storage.delete(Path.of("a"), null, null, -2L).join();
        assertEquals(2, nodesWithSamples(storage, Path.of()));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void deleteRootWithoutDepthDeletesAll(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        storage.delete(Path.of(), null, null, null).join();
        assertEquals(0, nodesWithSamples(storage, Path.of()));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void deleteInterval(Supplier<Storage> factory) {
        Path c = Path.of("a", "b", "c");

        Storage storage = filled(factory);
        storage.delete(c, t(30), t(40), 0L).join(); // start is exclusive
        assertEquals(1, nodesWithSamples(storage, c));
        storage.delete(c, t(30), t(30), 0L).join(); // equal bounds select nothing
        assertEquals(1, nodesWithSamples(storage, c));
        storage.delete(c, t(20), t(30), 0L).join(); // end is inclusive
        assertEquals(0, nodesWithSamples(storage, c));
        close(storage);

        storage = filled(factory);
        storage.delete(c, t(40), t(30), 0L).join(); // reversed: end <= t < time
        assertEquals(0, nodesWithSamples(storage, c));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void responsesAreIndependentOfStorage(Supplier<Storage> factory) {
        Storage storage = filled(factory);
        SampleTree response = storage.tree(Path.of("a"), null, null, null, null).join();
        storage.delete(Path.of(), null, null, null).join();
        assertEquals(3, response.numberOfNodesWithSamples());
        close(storage);
    }
}
