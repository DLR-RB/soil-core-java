# SOIL Core in Java

This repository contains the core implementation of `SOIL` for Java.
It contains the primitives, interfaces, and definitions required to write your own
components and connect them. It also provides some implementations of transport layers,
including JSON serialization and TCP socket connections.

## Requirements

- Java 21 or newer
- Maven (a Maven wrapper `./mvnw` is included)

## Building

```bash
./mvnw -q -o install
```

The compiled classes end up in `target/`.

## Tests

```bash
./mvnw -q -o test
```

## Examples

Runnable examples live in [src/documentation/examples/](src/documentation/examples/) and
show the core concepts step by step:

- `Library.java` — the data model: values, samples, and the `SampleTree`.
- `WeatherStation.java` — hierarchical data: nested trees and sample histories.
- `DeviceManager.java` — the storage layer: reading and writing via `InMemoryStorage`.
- `SensorNetwork.java` — a complete multi-client sensor network with TCP connections,
  message framing, JSON encoding, request/response patterns, and publish/subscribe.

To run an example, build the project first, then e.g.:

```bash
./mvnw -q -o compile
java -cp "target/classes:$(find ~/.m2 -name 'annotations-*.jar' | head -1)" soil.examples.Library
```

For `SensorNetwork.java`, compile and run directly:

```bash
javac -cp "target/classes:$(find ~/.m2 -name 'annotations-*.jar' | head -1)" \
  -d target/examples-classes src/documentation/examples/SensorNetwork.java
java -cp "target/examples-classes:target/classes:$(find ~/.m2 -name 'annotations-*.jar' | head -1)" \
  soil.examples.SensorNetwork
```

The `SensorNetwork` example demonstrates a complete multi-client sensor network:

- **Server**: Listens on port 9999, accepts multiple connections, stores sensor data in a shared `InMemoryStorage`, and exposes it via `HostedObservable` for publish/subscribe.
- **Sensor Clients**: Simulate sensor devices that send temperature/humidity readings to the server.
- **Monitor Client**: Requests historical data from the server's storage using the `RemoteStorage` API.
- **Subscriber Client**: Subscribes to specific paths and receives only data matching its subscriptions using the `RemoteObservableStorage` API.

## Documentation

- [best_practice.md](src/documentation/best_practice.md) — a quick, hands-on introduction
  to the core concepts and how they fit together.
