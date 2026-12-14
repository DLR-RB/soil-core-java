// This example shows how to store and read data with SOIL Core's storage component.
// It writes sensor readings to an in-memory storage and reads them back,
// including a look at the full history of a path.
//
// Storage here is `InMemoryStorage`: a real component that acts as both a
// Provider (you can read from it) and a Receiver (you can write to it).
//
// Run it from the repository root:
//   mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.DeviceManager

package de.dlr.soil.examples;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.storage.InMemoryStorage;

import java.time.Instant;

public class DeviceManager {

    public static void main(String[] args) {
        // 1. Create a storage. It keeps all data in memory and acts as
        //    both a Provider (reader) and Receiver (writer).
        InMemoryStorage storage = new InMemoryStorage();

        Instant t0 = Instant.parse("2020-01-01T00:00:00Z");

        // 2. Write readings. Storage paths work like folder paths,
        //    and each path can hold a history of samples.
        storage.accept(new Value.DoubleValue(21.5), Path.of("temperature"), t0);
        storage.accept(new Value.DoubleValue(22.1), Path.of("temperature"), t0.plusSeconds(60));
        storage.accept(new Value.DoubleValue(63.0), Path.of("humidity"), t0);

        System.out.println("Wrote temperature and humidity readings to storage.");

        // 3. Read the latest value of a path.
        SampleTree latestTemp = storage.tree(Path.of("temperature"), null, null, null, null).join();
        Sample newest = latestTemp.newestSample();
        System.out.println("\n=== Latest temperature ===");
        System.out.println(newest.value() + " @ " + newest.timestamp());

        // 4. Read the whole history of a path (all samples).
        //    Without a start time, a storage returns the newest sample first.
        System.out.println("\n=== Full temperature history ===");
        for (Sample sample : storage.samples(Path.of("temperature"), null, null).join()) {
            System.out.println(sample.value() + " @ " + sample.timestamp());
        }

        // InMemoryStorage runs a background thread, so release it when done.
        storage.shutdown();
    }
}
