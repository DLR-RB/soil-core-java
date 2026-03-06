package soil.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;


public class CurrentStateStorageTests {

    @Test
    void testSetGet() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample sample = new Sample(Value.of(3.14), Instant.now());
        Path path = new Path("some");
        storage.receive(sample, path).join();
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(sample, stored);
    }

    @Test
    void testUpdateWithNewer() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample sample = new Sample(Value.of(3.14), Instant.now());
        Path path = new Path("some");
        storage.receive(Value.nullValue(), path, sample.timestamp().minus(1, ChronoUnit.SECONDS)); // Value to be overwritten
        storage.receive(sample, path).join();
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(sample, stored);
    }

    @Test
    void testRetainNewer() {
        CurrentStateStorage storage = new CurrentStateStorage();
        Sample newer = new Sample(Value.of(3.14), Instant.now());
        Sample older = new Sample(Value.nullValue(), newer.timestamp().minus(1, ChronoUnit.SECONDS));
        Path path = new Path("some");
        storage.receive(newer, path).join(); // Store newer sample
        storage.receive(older, path).join(); // Value not stored
        Sample stored = storage.currentSample(path).join();
        assertNotNull(stored);
        assertEquals(newer, stored);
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
        storage.receive(samples, path).join();
        List<Sample> stored = storage.samples(path).join();
        assertNotNull(stored);
        assertEquals(1, stored.size());
    }
}
