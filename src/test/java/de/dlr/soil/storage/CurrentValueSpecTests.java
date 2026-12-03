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
 * The current value is the newest sample, requested with a `count` of 1 and neither `time` nor `end`
 * (Messages.md, "Range intervals and limiting"). It doesn't depend on the clock of the component,
 * since SOIL allows components without a clock, and doesn't define the time that is used for timestamps.
 */
class CurrentValueSpecTests {

    static Stream<Supplier<Storage>> storages() {
        return Stream.of(InMemoryStorage::new, CurrentStateStorage::new);
    }

    private static final Path PATH = Path.of("a");

    /** A time far in the future, relative to the clock of the machine */
    private static final Instant FUTURE = Instant.now().plusSeconds(10L * 365 * 24 * 3600);

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private static void close(Storage storage) {
        if (storage instanceof Actor actor) {
            actor.shutdown();
        }
    }

    @ParameterizedTest
    @MethodSource("storages")
    void currentSampleIsTheNewestSample(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), PATH).join();
        storage.accept(new Sample(Value.of(2), FUTURE), PATH).join();

        Sample current = storage.currentSample(PATH).join();
        assertEquals(new Sample(Value.of(2), FUTURE), current);
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void currentSampleOfTimeBaseOtherThanTheClock(Supplier<Storage> factory) {
        // E.g. a mission time counting from 0, or a counter
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(0)), PATH).join();
        storage.accept(new Sample(Value.of(2), t(5)), PATH).join();

        assertEquals(Value.of(2), storage.currentSample(PATH).join().value());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void currentTreeContainsTheNewestSamples(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), PATH).join();
        storage.accept(new Sample(Value.of(2), FUTURE), PATH).join();
        storage.accept(new Sample(Value.of(3), t(10)), PATH.appending("b")).join();
        storage.accept(new Sample(Value.of(4), FUTURE), PATH.appending("b")).join();

        SampleTree tree = storage.currentTree(PATH).join();
        assertEquals(Value.of(2), tree.newestValue());
        assertEquals(Value.of(4), tree.getChild("b").newestValue());
        assertEquals(1, tree.samples().size());

        SampleTree shallow = storage.currentTree(PATH, 0L).join();
        assertEquals(Value.of(2), shallow.newestValue());
        assertNull(shallow.getChild("b"));
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void nodeProvidesTheCurrentValue(Supplier<Storage> factory) {
        Storage storage = factory.get();
        storage.accept(new Sample(Value.of(1), t(10)), PATH).join();
        storage.accept(new Sample(Value.of(2), FUTURE), PATH).join();

        assertEquals(Value.of(2), storage.at(PATH).currentValue().join());
        assertEquals(Value.of(2), storage.at(PATH).currentTree().join().newestValue());
        close(storage);
    }

    @ParameterizedTest
    @MethodSource("storages")
    void currentSampleOfMissingPathIsNull(Supplier<Storage> factory) {
        Storage storage = factory.get();
        assertNull(storage.currentSample(PATH).join());
        assertTrue(storage.currentTree(PATH).join().isEmpty());
        close(storage);
    }
}
