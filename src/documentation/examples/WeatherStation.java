// This example shows hierarchical data in SOIL Core: a SampleTree can hold not only
// values, but also nested trees and a *history* of samples at the same path.
//
// Run it after building the project:
//   ./mvnw -q compile
//   java -cp "target/classes:$(find ~/.m2 -name 'annotations-*.jar' | head -1)" \
//        de.dlr.soil.examples.WeatherStation

package de.dlr.soil.examples;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class WeatherStation {

    // A sensor reading is a MAP value carrying both the number and its unit,
    // e.g. {value: 21.5, unit: "C"}.
    static Value sensorValue(double value, String unit) {
        return new Value.MapValue(Map.of(
            "value", new Value.DoubleValue(value),
            "unit", new Value.StringValue(unit)
        ));
    }

    static void printTree(SampleTree tree, String indent, int depth) {
        if (depth == 0) {
            return;
        }
        for (var entry : tree.children.entrySet()) {
            var node = entry.getValue();
            Sample newest = node.newestSample();
            System.out.println(indent + entry.getKey() + " -> " +
                (newest == null ? "(empty)" : newest.value()));
            // If a path has more than one sample, show them all (the history).
            if (node.samples().size() > 1) {
                for (Sample s : node.samples()) {
                    System.out.println(indent + "  " + s.value() + " @ " + s.timestamp());
                }
            }
            printTree(node, indent + "  ", depth - 1);
        }
    }

    public static void main(String[] args) {
        // 1. Build a nested tree for a weather station.
        SampleTree station = new SampleTree();

        // Station name and a location nested under "location".
        station.addChild("name", Value.of("Berlin-Central"));
        SampleTree location = new SampleTree();
        location.addChild("city", Value.of("Berlin"));
        location.addChild("latitude", Value.of(52.52));
        location.addChild("longitude", Value.of(13.405));
        station.merge(location, Path.of("location"));

        // 2. Record a small history of readings.
        //    Each sensor is its own path, so a path can hold many samples over time.
        Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
        station.addChild("temperature", sensorValue(21.5, "C"), t0);
        station.addChild("temperature", sensorValue(22.1, "C"), t0.plusSeconds(60));
        station.addChild("humidity", sensorValue(63.0, "%"), t0);
        station.addChild("pressure", sensorValue(1013.25, "hPa"), t0.plusSeconds(120));

        System.out.println("=== Stored tree ===");
        printTree(station, "  ", 3);

        // 3. Read a single value: the latest sample at a path.
        Sample latestTemp = station.getChild("temperature").newestSample();
        Map<String, Value> m = latestTemp.value().mapValue();
        System.out.println("\n=== Latest temperature ===");
        String temp = m.get("value").rawValue().toString();
        String unit = m.get("unit").rawValue().toString();
        System.out.println(temp + unit);

        // 4. Read a whole history: all samples at a path, oldest first.
        List<Sample> allHumidity = station.getChild("humidity").samples();
        System.out.println("\n=== Humidity readings (" + allHumidity.size() + ") ===");
        for (Sample s : allHumidity) {
            System.out.println(s.value() + " @ " + s.timestamp());
        }

        // 5. Read a nested child through its full path.
        System.out.println("\n=== Location ===");
        SampleTree loc = station.getChild("location");
        System.out.println("city: " + loc.getChild("city").newestSample().value());
    }
}
