// Your own components: a sensor that is read on request (a Provider), and an actuator
// that reacts to the data it is sent (a Receiver). Replace the simulated hardware with your own.
//
// Run it from the repository root:
//   mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.OwnComponent

package de.dlr.soil.examples;

import de.dlr.soil.components.Provider;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.connection.ProxyProvider;
import de.dlr.soil.connection.ProxyReceiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public class OwnComponent {

    // A sensor only measures when it is asked, so it keeps no history
    static class TemperatureSensor implements Provider {

        private double readHardware() {
            return 21.5; // Simulated
        }

        @Override
        public @NotNull CompletableFuture<SampleTree> tree(
                @NotNull Path path, @Nullable Instant start, @Nullable Instant end,
                @Nullable Long depth, @Nullable Long limitPerNode) {
            // Paths are relative to the component. It only has a value at its root.
            if (!path.isEmpty()) {
                return CompletableFuture.completedFuture(SampleTree.empty());
            }
            SampleTree current = new SampleTree(Value.of(readHardware()), Instant.now());
            // Apply the interval and the limit of the request
            return CompletableFuture.completedFuture(current.tree(start, end, depth, limitPerNode));
        }
    }

    // A heater is switched by sending it a target temperature
    static class Heater implements Receiver {

        @Override
        public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
            Sample newest = tree.newestSample();
            // Ignore everything that the component doesn't understand
            if (path.isEmpty() && newest != null && newest.value() instanceof Value.DoubleValue target) {
                System.out.println("Heater target set to " + target.value() + " °C");
            }
            return CompletableFuture.completedFuture(null);
        }
    }

    public static void main(String[] args) {
        // Mount the components at paths, so that they appear as one tree
        ProxyProvider inputs = new ProxyProvider();
        inputs.registerProvider(new TemperatureSensor(), Path.of("room", "temperature"));

        ProxyReceiver outputs = new ProxyReceiver();
        outputs.registerReceiver(new Heater(), Path.of("room", "heater"));

        Sample temperature = inputs.currentSample(Path.of("room", "temperature")).join();
        System.out.println("Measured: " + temperature);

        outputs.accept(Value.of(23.0), Path.of("room", "heater")).join();
    }
}
