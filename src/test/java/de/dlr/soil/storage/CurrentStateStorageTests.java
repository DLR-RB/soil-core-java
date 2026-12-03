package de.dlr.soil.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.Value;


public class CurrentStateStorageTests {

    @Test
    void testSetGet() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample sample = new Sample(Value.of(3.14), Instant.now());
        Path path = new Path("some");
        storage.accept(sample, path).join();
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(sample, stored);

        storage.shutdown();
    }

    @Test
    void testUpdateWithNewer() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample sample = new Sample(Value.of(3.14), Instant.now());
        Path path = new Path("some");
        storage.accept(Value.nullValue(), path, sample.time().minus(1, ChronoUnit.SECONDS)); // Value to be overwritten
        storage.accept(sample, path).join();
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(sample, stored);

        storage.shutdown();
    }

    @Test
    void testRetainNewer() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample newer = new Sample(Value.of(3.14), Instant.now());
        Sample older = new Sample(Value.nullValue(), newer.time().minus(1, ChronoUnit.SECONDS));
        Path path = new Path("some");
        storage.accept(newer, path).join(); // Store newer sample
        storage.accept(older, path).join(); // Value not stored
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(newer, stored);

        storage.shutdown();
    }

    @Test
    void testSingleSampleStored() {
        CurrentStateStorage storage = new CurrentStateStorage();
        List<Sample> samples = List.of(
            new Sample(Value.of(2), Instant.ofEpochSecond(1)),
            new Sample(Value.of(4), Instant.ofEpochSecond(2)),
            new Sample(Value.of(6), Instant.ofEpochSecond(3)),
            new Sample(Value.of(8), Instant.ofEpochSecond(4))
        );
        Path path = new Path("some");
        storage.accept(samples, path).join();
        List<Sample> stored = storage.samples(path).join();
        assertNotNull(stored);
        assertEquals(1, stored.size());

        storage.shutdown();
    }

    @Test
    void testDelete() {
        CurrentStateStorage storage = new CurrentStateStorage();
        List<Sample> samples = List.of(
                new Sample(Value.of(2), Instant.ofEpochSecond(1)),
                new Sample(Value.of(4), Instant.ofEpochSecond(2)),
                new Sample(Value.of(6), Instant.ofEpochSecond(3)),
                new Sample(Value.of(8), Instant.ofEpochSecond(4))
        );
        Path path = new Path("some");
        storage.accept(samples, path).join();
        storage.delete(path).join();

        List<Sample> stored = storage.samples(path).join();
        assertNotNull(stored);
        assertEquals(0, stored.size());

        storage.shutdown();
    }
}
