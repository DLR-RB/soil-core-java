# SOIL Core in Java

This repository contains the core implementation of `SOIL` for Java.
It contains the primitives, interfaces, and definitions required to write your own
components and connect them. It also provides some implementations of transport layers,
including JSON, binary and protobuf encodings and TCP and UDP connections.

## Start here

`SOIL` is a concept for exchanging data between systems:

- Data is a **tree**. Each node is addressed by a **path** like `["room", "temperature"]`,
  and holds **samples**: values with timestamps.
- **Components** exchange parts of this tree. They can accept data, provide it on request, store it,
  or send updates to subscribers.
- Local and remote components are used in the same way, over any transport and encoding.

The concepts are described independently of Java in the
[SOIL documentation](https://github.com/DLR-RB/soil-documentation), in particular the
[data model](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Model.md),
[components](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Components.md) and
[messages](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Messages.md).

To see two components talk to each other, run the quickstart example:

```bash
mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.Quickstart
```

Then read the [guide](src/documentation/best_practice.md), which explains it step by step.

## Requirements

- Java 21 or newer
- Maven, to build from source

## Using the library

The library is available on Maven Central:

```xml
<dependency>
    <groupId>de.dlr.gsoc.mcds.soil</groupId>
    <artifactId>soil-core</artifactId>
    <version>1.6.0</version>
</dependency>
```

The documentation and examples in this repository describe the current source,
which may contain features that are not released yet, see the [CHANGELOG](CHANGELOG.md).

## Building

```bash
mvn install
```

The compiled classes end up in `target/`.

## Tests

```bash
mvn test
```

This also compiles and runs the examples.

## Examples

Runnable examples are in [src/documentation/examples/](src/documentation/examples/):

| Example               | Shows                                                                     |
|:----------------------|:--------------------------------------------------------------------------|
| `Quickstart.java`     | A server and a client: write, read and subscribe over TCP                 |
| `OwnComponent.java`   | Your own sensor (provider) and actuator (receiver)                        |
| `Library.java`        | The data model: values, samples and trees                                 |
| `WeatherStation.java` | Hierarchical data: nested trees and sample histories                      |
| `DeviceManager.java`  | Writing to and reading from `InMemoryStorage`                             |
| `SensorNetwork.java`  | Several clients, TCP or UDP, JSON encodings, subscriptions and exclusions |

Run any of them with the command above, replacing the class name.

## Documentation

- [Guide](src/documentation/best_practice.md): a hands-on introduction to the core concepts
- [Protobuf encoding](src/documentation/protobuf.md): usage, limitations and interoperability tests

## Copyright and license

### Copyright

SOIL Core Implementation in Java (soil-core-java)

Copyright 2026 DLR - Deutsches Zentrum für Luft- und Raumfahrt e.V.

This product was developed at DLR - GSOC (German Space Operations Center at the German Aerospace Center DLR, https://www.dlr.de/).

### License

This repository is provided under the [MIT license](LICENSE.txt).

## Contributing

Contributions to this project are welcome.
You may open issues, fix or expand documentation, provide new functionality or create more and better tests.
If you have a minor contribution you can open a pull request right away.
For any major contribution please open an issue first or discuss with the repository maintainer.
Please also note that you need to fill out and sign a [contributor license agreement](SOIL%20Individual%20Contributor%20Agreement.pdf).
