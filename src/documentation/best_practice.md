# SOIL Core in Java - Guide

A hands-on introduction to SOIL with Java. It starts with two components talking to each other,
and then explains the parts. The concepts themselves are described in the
[SOIL documentation](https://github.com/DLR-RB/soil-documentation).

- [1. First program](#1-first-program)
- [2. Data](#2-data)
- [3. Components](#3-components)
- [4. Remote components](#4-remote-components)
- [5. Your own components](#5-your-own-components)
- [6. Transports and encodings](#6-transports-and-encodings)
- [7. Messages](#7-messages)

## 1. First program

If you are new to SOIL, first run [`HelloSoil.java`](examples/HelloSoil.java), which only sends and receives one value
(see the [quick start](quickstart.md)).

[`Quickstart.java`](examples/Quickstart.java) runs a server, which hosts a storage, and a client, which uses it.
Run it from the repository root:

```bash
mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.Quickstart
```

```
Update for [room, temperature]: 21.5 (double)
Current value: 21.5 (double) (2026-01-01T12:00:00Z)
```

The client does three things with the storage of the server:

```java
// Subscribe: the receiver is called for every new value below "room"
remote.setReceiver(receiver).join();
remote.subscribe(Path.of("room"), null).join();

// Write a value with the current time
remote.acceptCurrent(Value.of(21.5), Path.of("room", "temperature")).join();

// Read the current value
SampleTree result = remote.currentTree(Path.of("room", "temperature"), 0L).join();
```

`remote` behaves like a local storage, but sends messages over a connection.
The rest of this guide explains these parts.

## 2. Data

| Concept      | What it is                                                             |
|:-------------|:-----------------------------------------------------------------------|
| `Path`       | A list of names which identifies a node, e.g. `Path.of("room", "temperature")` |
| `Value`      | A single piece of data: integer, double, string, binary data, path, list, map or null |
| `Sample`     | A `Value` with an optional timestamp                                   |
| `SampleTree` | A tree of nodes, where each node holds samples and child nodes         |

`Value` is a sealed interface. Create simple values with `Value.of(...)`, and maps and lists
with `Value.MapValue` and `Value.ListValue`:

```java
Value book = new Value.MapValue(Map.of(
    "title", Value.of("1984"),
    "year", Value.of(1949)
));

Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
SampleTree library = new SampleTree();
library.addChild("visitors", Value.of(1200), t0);
library.addChild("visitors", Value.of(1350), t0.plusSeconds(86400));

Sample newest = library.getChild("visitors").newestSample();   // 1350
List<Sample> history = library.getChild("visitors").samples(); // in the order added
```

A node holds **at most one sample per timestamp**, and samples without a timestamp count as having the same one.
Storages and decoders replace the older sample. A `SampleTree` is a plain container which doesn't check this,
so give the samples that you add yourself different timestamps.

See [`Library.java`](examples/Library.java) and [`WeatherStation.java`](examples/WeatherStation.java).

## 3. Components

A component takes one or more roles, each of which is an interface:

| Interface           | Operations                             | Use it for                                   |
|:--------------------|:---------------------------------------|:---------------------------------------------|
| `Receiver`          | `accept`                               | Actuators, displays, anything that takes data |
| `Provider`          | `tree`, `samples`, `currentSample`     | Sensors which are read on request            |
| `Storage`           | Both, and `delete`                     | Databases and buffers                        |
| `Observable`        | `subscribe`, `unsubscribe`, `setReceiver` | Sources of updates                        |
| `ObservableStorage` | Storage and observable                 | A storage which reports changes              |

`InMemoryStorage` is the simplest storage:

```java
InMemoryStorage storage = new InMemoryStorage();
storage.accept(Value.of(21.5), Path.of("temperature"), t0).join();
storage.accept(Value.of(22.1), Path.of("temperature"), t0.plusSeconds(60)).join();

// The current value
Sample current = storage.currentSample(Path.of("temperature")).join();

// The history, newest first
List<Sample> history = storage.samples(Path.of("temperature")).join();

storage.shutdown(); // InMemoryStorage runs a background thread
```

All operations return a `CompletableFuture`, and may complete in any order.
Wait for an operation (e.g. with `join()`) if the next one depends on it.

See [`DeviceManager.java`](examples/DeviceManager.java).

## 4. Remote components

To use a component over a connection, one side **hosts** it, and the other side uses a **remote** component:

| Host side                 | Other side                | Purpose                     |
|:--------------------------|:--------------------------|:----------------------------|
| `HostedStorage`           | `RemoteStorage`           | Write, read and delete      |
| `HostedObservable`        | `RemoteObservable`        | Subscribe to updates        |
| `HostedObservableStorage` | `RemoteObservableStorage` | Both                        |

Both sides start with a `MessageConnection`, which is built from layers:

```java
MessageConnection messages(StreamConnection stream) {
    return stream.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
}
```

The server creates the hosted component for each new connection:

```java
InMemoryStorage data = new InMemoryStorage();
MultiSubscriberStorage shared = new MultiSubscriberStorage(data);

TcpSocketServer server = new TcpSocketServer(9999);
server.onConnection(stream -> {
    MessageConnection connection = messages(stream);
    // Each connection needs its own subscription
    StorageSubscription subscription = shared.createSubscription();
    new HostedObservableStorage(subscription, connection);
    connection.onClose(() -> {
        shared.removeSubscription(subscription);
        connection.close(); // release the resources of the connection
    });
});
server.start();
```

The client wraps its connection:

```java
MessageConnection connection = messages(new TcpSocketClient("localhost", 9999).connect());
RemoteObservableStorage remote = new RemoteObservableStorage(connection);
```

Things to keep in mind:

- **No acknowledgements.** Only requests are answered. The future of a write or subscription completes
  once the message is sent, not once the other side has processed it.
- **No ordering.** Messages may be processed in a different order than they were sent. To read data back
  after writing it, wait for an update which contains it, or request it again.
- **Echoes.** A client which writes below a path it is subscribed to receives its own data.
- **Timeouts.** A request completes after a timeout (30 seconds by default) with the data received until then.

See [`SensorNetwork.java`](examples/SensorNetwork.java) for several clients and subscription exclusions,
and the [implementation notes](implementation.md) for timeouts, buffers and limits.

## 5. Your own components

Implement the interface of the role which your device has.
A receiver only needs `accept`:

```java
class Heater implements Receiver {
    @Override
    public CompletableFuture<Void> accept(SampleTree tree, Path path) {
        Sample newest = tree.newestSample();
        if (path.isEmpty() && newest != null && newest.value() instanceof Value.DoubleValue target) {
            System.out.println("Heater target set to " + target.value() + " °C");
        }
        return CompletableFuture.completedFuture(null);
    }
}
```

A component only sees paths relative to itself. Mount components at paths to combine them into one tree:

```java
ProxyReceiver outputs = new ProxyReceiver();
outputs.registerReceiver(new Heater(), Path.of("room", "heater"));

outputs.accept(Value.of(23.0), Path.of("room", "heater")).join();
```

[`OwnComponent.java`](examples/OwnComponent.java) also shows a sensor which implements `Provider`, mounted with a `ProxyProvider`.

To use your component remotely, implement `Storage` (accept, read and delete) and pass it to
`HostedStorage`, or to `new MultiSubscriberStorage(...)` in the server above.
`ProxyStorage` combines several storages into one tree.

## 6. Transports and encodings

The transport and the encoding are independent, and both sides must use the same ones.

| Transport | Connection                                 | Characteristics                                      |
|:----------|:-------------------------------------------|:-----------------------------------------------------|
| TCP       | `TcpSocketServer`, `TcpSocketClient`       | A byte stream, which needs a framing                 |
| UDP       | `UdpSocket`                                | Keeps message boundaries, but messages can get lost  |

SOIL assumes that no messages are lost, so only use UDP if losses are rare or acceptable.

| Encoding              | Characteristics                                   |
|:----------------------|:--------------------------------------------------|
| `JsonEncoding`        | Readable, good for development, largest messages  |
| `CompactJsonEncoding` | Readable, with short keys and type codes          |
| `BinaryEncoding`      | Compact binary format                             |
| `ProtobufEncoding`    | Protocol Buffers, see [details](protobuf.md)      |

With UDP, only the encoding is applied:

```java
UdpSocket socket = new UdpSocket(0);
MessageConnection udp = socket.connect("localhost", 9999).apply(new BinaryEncoding());
```

All encodings also implement `ValueEncoding`, to store single values, e.g. in files or databases.
Data which can't be decoded is rejected with a `DecodingException`.

## 7. Messages

Remote and hosted components create and process messages, so you usually don't need to.
You do if you implement a component which talks to a connection directly:

```java
SampleTree tree = new SampleTree(Value.of(21.5));
Message data = Message.tree(tree, Path.of("temperature"));

Message request = Message.request(
    Path.of("sensors"),  // path to read
    null, null,          // start and end time
    null,                // maximum number of samples per node
    null,                // depth (null: the full subtree)
    42L);                // id to match the responses

Message include = Message.subscribe(Path.of("sensors"), null);
Message exclude = Message.unsubscribe(Path.of("sensors", "basement"), null);
```

The meaning of each field is described in
[Messages](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Messages.md).
