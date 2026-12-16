package de.dlr.soil.examples;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Run the documented examples, so that they keep working. */
@Timeout(60)
class ExamplesTests {

    private interface Example {
        void run() throws Exception;
    }

    private static String output(Example example) throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            example.run();
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static void assertContains(String output, String expected) {
        assertTrue(output.contains(expected), "Missing '" + expected + "' in:\n" + output);
    }

    @Test
    void helloSoil() throws Exception {
        String output = output(() -> HelloSoil.main(new String[0]));
        assertContains(output, "Received at [room, temperature]: 21.5");
    }

    @Test
    void quickstart() throws Exception {
        String output = output(() -> Quickstart.main(new String[0]));
        assertContains(output, "Update for [room, temperature]: 21.5");
        assertContains(output, "Current value: 21.5");
    }

    @Test
    void ownComponent() throws Exception {
        String output = output(() -> OwnComponent.main(new String[0]));
        assertContains(output, "Measured: 21.5");
        assertContains(output, "Heater target set to 23.0");
    }

    @Test
    void library() throws Exception {
        String output = output(() -> Library.main(new String[0]));
        assertContains(output, "1984 by George Orwell (1949)");
        assertContains(output, "1350");
    }

    @Test
    void weatherStation() throws Exception {
        assertContains(output(() -> WeatherStation.main(new String[0])), "city: 'Berlin'");
    }

    @Test
    void deviceManager() throws Exception {
        assertContains(output(() -> DeviceManager.main(new String[0])), "22.1");
    }

    @Test
    void sensorNetwork() throws Exception {
        String output = output(() -> SensorNetwork.main(new String[0]));
        assertContains(output, "Total readings after humidity send: 3");
        assertContains(output, "Total after unsubscribe: 3");
    }
}
