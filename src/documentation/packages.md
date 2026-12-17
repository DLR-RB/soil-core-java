# SOIL Core in Java - Packages and features

An overview of the packages of the library, and what is implemented in each.
All packages are below `de.dlr.soil`. For the behavior of the features, see the
[implementation notes](implementation.md).

## Structure

```
de.dlr.soil
├── data            Values, samples, trees, paths and timestamps
├── components      The roles of components, as interfaces
├── storage         Storages which keep data in memory
├── subscriptions   Subscription rules, and sharing subscriptions
├── connection      Hosted, remote and proxy components
├── nodes           Views of a component at a path
│   ├── tree
│   ├── receiver    (typed, defaults)
│   ├── provider    (typed, defaults)
│   └── storage     (typed, defaults)
├── messaging       Messages and message connections
├── encoding        Message and value encodings
│   ├── json        JSON and compact JSON
│   ├── binary
│   └── protobuf
├── framing         Frames and the sync byte framing
├── stream          Byte stream connections
├── interfaces      Transports
│   ├── tcp
│   └── udp
├── log             Loggers which write to the data tree
├── debug           Printing helpers
└── utils           Actors and buffers
```

A connection is built from the bottom up, and each step is a separate package:

```
interfaces.tcp  →  stream  →  framing  →  messaging + encoding  →  connection
   (socket)       (bytes)     (frames)         (messages)           (components)

interfaces.udp  ─────────────→  framing  →  messaging + encoding  →  connection
```

The only dependency at runtime are the [JetBrains annotations](https://github.com/JetBrains/java-annotations).

## Data and components

### `data`

The [data model](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Model.md).

| Type                | Purpose                                                                          |
|:--------------------|:---------------------------------------------------------------------------------|
| `Value`             | Sealed interface with a record for each type: null, integer, double, string, data, path, list and map |
| `ValueType`         | The type of a value                                                              |
| `Sample`            | A value with an optional timestamp                                               |
| `Path`              | An immutable list of names                                                       |
| `SampleTree`        | A tree of samples, with interval queries, deletion, sorted insertion and merging |
| `Tree<T>`           | A tree with one item of any type per node                                        |
| `BaseTree`          | The shared tree operations of `SampleTree`, `Tree` and `SubscriptionTree`        |
| `SubTree`, `NamedTree` | A tree together with its path or name                                         |
| `Timestamp`         | Microsecond rounding, conversion from Unix time, ordering of missing timestamps  |
| `Names`             | Unicode normalization of names                                                   |

### `components`

The [roles of components](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Components.md).
The interfaces also contain convenience methods, e.g. `acceptCurrent`, `currentSample`, `at(...)` and `logger(...)`.

| Interface           | Role                                                        |
|:--------------------|:------------------------------------------------------------|
| `Receiver`          | Accepts data                                                |
| `Provider`          | Provides data on request                                    |
| `Storage`           | `Receiver` and `Provider`, with deletion                    |
| `Distributor`       | Sends data to a receiver                                    |
| `Observable`        | A distributor with a subscription                           |
| `ObservableStorage` | `Storage` and `Observable`                                  |
| `Connection`        | Open state, closing and the close callback of a connection  |
| `Transmitter`       | Sends data with `send`. No class of the library implements it |

### `storage`

| Class                    | Purpose                                                             |
|:-------------------------|:--------------------------------------------------------------------|
| `InMemoryStorage`        | Keeps the history of all nodes                                      |
| `CurrentStateStorage`    | Keeps only the newest sample of each node                           |
| `MultiSubscriberStorage` | Shares a storage between several subscribers, e.g. the clients of a server |
| `ObservingStorage`       | Makes a storage observable for a single receiver                    |

The library has no persistent storage. Implement `Storage` to add one.

### `subscriptions`

| Class                                | Purpose                                                              |
|:-------------------------------------|:---------------------------------------------------------------------|
| `SubscriptionTree`, `SubscriptionRules` | Include and exclude rules with depths, and trimming data to them  |
| `StorageSubscription`                | The subscription of one subscriber of a storage                      |
| `SubscriptionProxy`, `Subscription`  | Several independent subscriptions on top of one observable, e.g. one remote connection |

## Connecting components

### `connection`

| Class                     | Purpose                                                                 |
|:--------------------------|:------------------------------------------------------------------------|
| `HostedStorage`           | Exposes a storage over a connection                                     |
| `HostedObservable`        | Exposes an observable over a connection                                 |
| `HostedObservableStorage` | Both                                                                    |
| `RemoteStorage`           | Uses a storage on the other side of a connection                        |
| `RemoteObservable`        | Subscribes to an observable on the other side                           |
| `RemoteObservableStorage` | Both                                                                    |
| `RemoteTransmitter`       | A data connection: receives pushed data, and sends data                 |
| `DataMessageSplitter`     | Connection layer which sends only one sample per data message           |
| `ProxyReceiver`, `ProxyProvider`, `ProxyStorage` | Combine components mounted at different paths    |
| `MultiDistributor`        | Forwards data to several receivers                                      |
| `RemoteDataRequests`, `DataRequest`, `RemoteDataForwarder` | Collect responses, and forward pushed data |

### `nodes`

A node is a view of a component at a path, with all paths relative to it.
Create one with `at(...)` or `root()` on a component.

There are nodes for receivers, providers and storages, and typed variants for
integers, doubles, strings, data and paths (e.g. `storage.intNode("room", "count")`).
The `typed` packages contain the interfaces, and the `defaults` packages the classes.

## Messages and transport

### `messaging`

| Type                                  | Purpose                                                       |
|:--------------------------------------|:--------------------------------------------------------------|
| `Message`, `MessageType`              | The six [messages](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Messages.md), with factory methods |
| `MessageConnection`                   | A connection which sends and receives messages                |
| `MessageReceiver`, `MessageDistributor` | The two sides of receiving messages                         |
| `DecodedConnection`                   | Applies a message encoding to a frame connection              |

### `encoding`

`MessageEncoding` converts messages, `ValueEncoding` converts single values, and `DecodingException` reports invalid data.
Each of the four encodings implements both interfaces:

| Class                                        | Specification                                                                 |
|:---------------------------------------------|:------------------------------------------------------------------------------|
| `json.JsonEncoding`                          | [JSON](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Encodings/JSON.md) |
| `json.CompactJsonEncoding`                   | [Compact JSON](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Encodings/Compact%20JSON.md) |
| `binary.BinaryEncoding`                      | [Binary](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Encodings/Binary.md) |
| `protobuf.ProtobufEncoding` (since 1.7.0, not released yet) | [Protobuf](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Encodings/protobuf/Protobuf.md), see [notes](protobuf.md) |

The JSON parser and the protobuf wire format are implemented in the library.

### `framing` and `stream`

`SyncByteLengthFraming` implements the [sync byte framing](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Framing.md).
Implement `StreamFraming` for another framing.
`StreamConnection` is a connection of bytes, and `DecodedStream` applies a framing to it,
which results in a `FrameConnection`.

### `interfaces`

| Class                                                        | Purpose                                                 |
|:-------------------------------------------------------------|:--------------------------------------------------------|
| `tcp.TcpSocketServer`, `tcp.TcpSocketClient`, `tcp.TcpSocketConnection` | TCP, as a `StreamConnection`                 |
| `udp.UdpSocket`, `udp.UdpConnection`                         | UDP, as a `FrameConnection` without framing             |

To add a transport, implement `StreamConnection` (bytes) or `FrameConnection` (separate blocks, e.g. WebSockets).

## Support

| Package | Contents                                                                                       |
|:--------|:-----------------------------------------------------------------------------------------------|
| `log`   | `Logger`, `DefaultLogger` (level in memory), `HierarchicalLogger` (level stored in the tree), `LogLevel`, `NoLogger`, `OptionalLogger` |
| `debug` | `PrintReceiver` prints received data, `PrintingConnection` prints all messages of a connection |
| `utils` | `Actor` (serial execution), `ByteRingBuffer`, `ReadableBuffer`, `PendingBuffer` (holds data until a receiver is set) |

## Not included

The library does not implement authentication, encryption or access control, see
[security](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Security.md).
