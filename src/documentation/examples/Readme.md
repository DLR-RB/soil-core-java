# SOIL Core in Java - Examples

| Example                                    | Shows                                                                     |
|:-------------------------------------------|:--------------------------------------------------------------------------|
| [`HelloSoil.java`](HelloSoil.java)         | Start here: send and receive one value over TCP                           |
| [`Quickstart.java`](Quickstart.java)       | A server and a client: write, read and subscribe over TCP                 |
| [`OwnComponent.java`](OwnComponent.java)   | Your own sensor (provider) and actuator (receiver)                        |
| [`Library.java`](Library.java)             | The data model: values, samples and trees                                 |
| [`WeatherStation.java`](WeatherStation.java) | Hierarchical data: nested trees and sample histories                    |
| [`DeviceManager.java`](DeviceManager.java) | Writing to and reading from `InMemoryStorage`                             |
| [`SensorNetwork.java`](SensorNetwork.java) | Several clients, TCP or UDP, JSON encodings, subscriptions and exclusions |

## Running an example

You need Java 21 or newer and Maven. Run this in the root of the repository,
replacing `HelloSoil` with the name of the example:

```bash
mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.HelloSoil
```

`HelloSoil` also runs without Maven, see the [quick start](../quickstart.md).

The examples are compiled and run as part of the tests (`mvn test`), so add a test to
[`ExamplesTests.java`](../../test/java/de/dlr/soil/examples/ExamplesTests.java) for a new example.
