# SOIL Core in Java - Quickstart

A hands-on introduction to the core concepts of SOIL Core in Java. The runnable examples in
[src/documentation/examples/](../examples/) back every concept shown below.


## Core concepts at a glance

These building blocks are used constantly:

| Concept | What it is | Analogy |
|---------|------------|---------|
| `Value` | A single piece of data (number, string, map, list, …) | a JSON value |
| `Sample` | A `Value` plus a timestamp | a value "at a point in time" |
| `SampleTree` | A tree of samples, addressed by paths | a folder structure that stores history |
| `Message` | A command or event for remote communication | a JSON-RPC request/response |
| Connection | `TcpSocketConnection` (stream) or `UdpConnection` (frames) | how data is delivered over the network |
| `MessageEncoding` | `JsonEncoding`, `CompactJsonEncoding` or `BinaryEncoding` | how messages are serialized to bytes |

Paths address data like file paths:
- `new Path("temperature")` or `new Path("device", "sensors", "0", "temp")`
- `Path.of("temperature")` or `Path.of("device", "sensors", "0", "temp")`

---

## 1. Values, Samples, SampleTrees, Messages

The `SampleTree` is the heart of the data model. Children are addressed by name, and a single path can hold *many* samples over time.

`Value` has no public constructor; it is a sealed interface. Use the record types directly:

```java
// A MAP value, like a JSON object.
Value book = new Value.MapValue(Map.of(
    "title",  new Value.StringValue("1984"),
    "author", new Value.StringValue("George Orwell"),
    "year",   new Value.IntegerValue(1949)
));

SampleTree tree = new SampleTree();
tree.addChild("books", book);   // add a value under the path "books"
tree.addChild("books", book);   // a second value -> now "books" has two samples (a history)

Sample newest = tree.getChild("books").newestSample();
```

A few things worth remembering:

- `addChild(name, value)` appends to the samples at that path.
- `getChild(name)` returns the node.
- `newestSample()` gives the most recent sample.
- `samples()` returns **all** samples at a path, oldest first - the full history.
- `Value.of(long)` / `Value.of(String)` create simple values; nested data uses `MapValue` / `ListValue`.

See the full example: **`Library.java`**.



### Messages for remote communication

At the heart of SOIL's communication is the `Message` type. Messages are what get sent over the wire between `Provider` and `Receiver`.

```java
// A DATA message carries a SampleTree to the receiver.
Message data = Message.tree(sampleTree, Path.of("temperature"));

// A REQUEST asks for data from the remote side.
Message request = Message.request(
    Path.of("sensors"),  // path to read
    null, null,          // start/end time (null = all time)
    null,                // limit per node
    null,                // depth (null = full subtree)
    42L                  // request ID for matching responses
);

// A SUBSCRIPTION tells the remote which data you want to receive.
// Inclusion (subscribe) and exclusion (unsubscribe) are separate methods.
Message include = Message.subscribe(Path.of("sensors"), null);
Message exclude = Message.unsubscribe(Path.of("sensors", "basement"), null);
```

Every message has:
- a `type` - `DATA`, `REQUEST`, `DELETION_REQUEST`, `SUBSCRIPTION_INCLUSION`, `SUBSCRIPTION_EXCLUSION` or `SUBSCRIPTION_DELETION`
- a `path` - where the data lives
- an optional `id` - for matching requests to responses (async communication)
- optional fields - time range, depth, limit, etc.

Note: Data messages are created with `Message.tree(tree, path)` or `Message.samples(samples, path)`.

See the full example: **`SensorNetwork.java`** (uses messages implicitly through `RemoteStorage` and `RemoteObservable`).

---

## 2. Hierarchical data and histories

A `SampleTree` can hold nested trees as well as sample histories. Combine both to model a real thing - for example, a weather station with a location and a history of readings:

```java
SampleTree station = new SampleTree();
station.addChild("name", Value.of("Berlin-Central"));

SampleTree location = new SampleTree();
location.addChild("city", Value.of("Berlin"));
location.addChild("latitude", Value.of(52.52));

station.merge(location, de.dlr.soil.data.Path.of("location"));  // nest under "location"

// History: multiple samples on the same path, each with its own time.
Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
Value sensor = new Value.MapValue(Map.of(
    "value", new Value.DoubleValue(21.5),
    "unit",  new Value.StringValue("C")
));
station.addChild("temperature", sensor, t0);
station.addChild("temperature", sensor, t0.plusSeconds(60));

// Read just the latest reading.
Sample latest = station.getChild("temperature").newestSample();
```

Nested nodes are read through their full path:

```java
String city = station.getChild("location").getChild("city").newestSample().value().toString();
```

See the full example: **`WeatherStation.java`**.

---

## 3. Storage: reading and writing components

`InMemoryStorage` stores data in memory and implements both roles at once:

- as a **Provider**, you can read from it (`tree(...)`, `samples(...)`),
- as a **Receiver**, you can write to it (`accept(...)`).

```java
InMemoryStorage storage = new InMemoryStorage();

Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
storage.accept(new Value.DoubleValue(21.5), de.dlr.soil.data.Path.of("temperature"), t0);
storage.accept(new Value.DoubleValue(22.1), de.dlr.soil.data.Path.of("temperature"), t0.plusSeconds(60));

// Read the latest value of a path.
Sample latest = storage.tree(de.dlr.soil.data.Path.of("temperature"), null, null, null, null).join().newestSample();

// Read the whole history of a path.
List<Sample> history = storage.samples(de.dlr.soil.data.Path.of("temperature"), null, null).join();

storage.shutdown();  // InMemoryStorage runs a background thread; release it when done.
```

The same `accept` / `tree` / `samples` calls work with any other storage - swap the in-memory implementation for a database or remote storage without changing your code. That is the point of SOIL's layering: your data access stays the same, the transport changes.

See the full example: **`DeviceManager.java`**.

---

## 4. Transport and Encoding

SOIL's communication is built on two independent layers:

### 4.1. Transport protocols: TCP vs UDP

| Protocol | When to use | Characteristics |
|----------|-------------|-----------------|
| **TCP** | Reliable delivery required | Stream-oriented, guarantees order and delivery, requires framing for message boundaries |
| **UDP** | Low latency, local networks | Message-oriented, no delivery guarantees, no framing needed |

Note that SOIL assumes lossless delivery of messages (see the transport layer requirements in the specification),
so UDP is only suitable if messages are rarely lost, or if losing messages is acceptable for the application.

The choice of transport affects how you build your connection chain:

```java
// TCP: StreamConnection + framing + encoding
TcpSocketConnection rawTcp = new TcpSocketClient(host, port).connect();
MessageConnection tcpConn = rawTcp
    .apply(new SyncByteLengthFraming())  // add message boundaries
    .apply(new JsonEncoding());           // add encoding

// UDP: FrameConnection + encoding (framing already done by UDP)
UdpConnection rawUdp = new UdpSocket(0).connect(host, port);
MessageConnection udpConn = rawUdp
    .apply(new JsonEncoding());           // encoding only
```

### 4.2. Message encodings: JSON, compact JSON and binary

| Encoding | When to use | Characteristics |
|----------|-------------|-----------------|
| **JsonEncoding** | Development, debugging, integration | Human-readable, self-documenting, largest payload |
| **CompactJsonEncoding** | Bandwidth-sensitive, still readable | 1-character keys, integer type codes, smaller payload |
| **BinaryEncoding** | Production, constrained links | Compact binary format, smallest payload |

```java
// `frames` is a FrameConnection, e.g. a UdpConnection or a TCP connection with framing applied

// JSON: readable, good for development
MessageConnection jsonConn = frames.apply(new JsonEncoding());

// Compact: smaller, still readable
MessageConnection compactConn = frames.apply(new CompactJsonEncoding());

// Binary: smallest
MessageConnection binaryConn = frames.apply(new BinaryEncoding());
```

All encodings also implement `ValueEncoding`, to store single values (e.g. in files or databases)
either with their type (`encodeValue`/`decodeValue`) or as content only (`encodeValueContent`/`decodeValueContent`).
Data that can't be decoded is rejected with a `DecodingException`.

### 4.3. Combining transport and encoding

The transport protocol and message encoding are independent choices.

The [`SensorNetwork.java`](../examples/SensorNetwork.java) example demonstrates switching between both options with simple enum flags:

```java
public enum Transport { TCP, UDP }
public enum Encoding { JSON, COMPACT_JSON }

// In main():
Transport transport = Transport.TCP;
Encoding encoding = Encoding.COMPACT_JSON;

// The same connection chain builder works for all combinations:
Connection raw = transport == Transport.TCP
    ? new TcpSocketClient(host, port).connect()
    : new UdpSocket(0).connect(host, port);
MessageConnection conn = transport == Transport.TCP
    ? toMessageConnectionTcp((StreamConnection) raw, encoding)
    : toMessageConnectionUdp((FrameConnection) raw, encoding);
```

---
