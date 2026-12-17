# SOIL Core in Java - Implementation notes

The [SOIL documentation](https://github.com/DLR-RB/soil-documentation) leaves many details to the implementations.
This document describes how the Java library handles them.
It describes the current source, see the [CHANGELOG](../../CHANGELOG.md) for what is released.

- [Data](#data)
- [Storages](#storages)
- [Requests and responses](#requests-and-responses)
- [Subscriptions](#subscriptions)
- [Connections](#connections)
- [Threads and resources](#threads-and-resources)
- [Limits](#limits)
- [Logging](#logging)

## Data

| Topic              | Behavior                                                                             |
|:-------------------|:-------------------------------------------------------------------------------------|
| Integers           | `long` (64 bit)                                                                      |
| Doubles            | `double`, including NaN and infinity                                                 |
| Timestamps         | `java.time.Instant`, rounded to microseconds by `Sample` and `Message`               |
| Missing timestamps | Kept by trees and encodings, sorted as "end of time"                                 |
| Names              | Path components, child names and map keys are converted to Unicode form NFC          |

Things to keep in mind:

- **`Value.ofRaw`** accepts `Long`, `Double`, `String`, `byte[]`, `Path`, and lists and maps of values.
  All other objects, including `Integer` and `Boolean`, result in a null value.
- **No copies.** `Value` keeps the arrays, lists and maps that it is given, and `Path(List)` keeps the list.
  Don't modify them afterwards. `SampleTree.copy()` copies the nodes, but not their sample lists.
- **`SampleTree` is a plain container.** `add` and `append` keep the order of insertion.
  `InMemoryStorage` requires sorted samples, which it ensures for data that it accepts,
  but not for a tree passed to its constructor.
- **Names in `children`.** `getChild` and `getOrCreateChild` normalize the name.
  Direct access to the `children` map doesn't.
- **Two meanings of "current".** `Provider.currentSample` returns the newest sample, independent of the clock.
  `SampleTree.currentSample` and `currentValue` skip samples in the future.
- **Equality.** Samples are equal if their values and their (microsecond) timestamps are equal.

## Storages

|                           | `InMemoryStorage`                    | `CurrentStateStorage`                      |
|:--------------------------|:-------------------------------------|:-------------------------------------------|
| Samples per node          | All, one per timestamp               | The newest one                             |
| Older sample received     | Inserted                             | Ignored                                    |
| Sample without timestamp  | Gets the time of storing             | Gets the time of storing                   |
| Nodes without samples     | Kept                                 | Kept, but left out of requests with samples |

- Both keep the data only in memory, without a size limit.
- Deletions don't remove nodes.
- The sample lists returned by `CurrentStateStorage` can't be modified.

## Requests and responses

### Responding (`HostedStorage`)

- Every response is a **single data message** with `count = 1`, also if there is no data.
  If the storage fails, then the response is empty.
- Large responses are **not split** automatically. A response which doesn't fit into a frame
  (65535 bytes) or a UDP datagram is not sent, and the requester runs into its timeout.
  Keep requests small with `depth` and `count`.

### Requesting (`RemoteStorage`)

- **Timeout:** 30 seconds by default, set with the constructor. The request then completes with the data received so far,
  which may be nothing. It doesn't fail, so an empty result can also mean that the other side didn't answer.
- **Responses without `count`:** The request only completes after the timeout.
- **Filtering:** Data outside of the requested path, depth or interval is dropped.
  The maximum number of samples per node (`count`) is **not** enforced.
- **Closed connections** don't complete requests early.
- **Ids** start at 1 for each `RemoteStorage`. Use only one per connection
  (`RemoteObservableStorage` contains one).

### `DataMessageSplitter`

The splitter is a `MessageConnection` which wraps another one, and only splits the messages that it sends.
It collects all messages of a response before sending them. There is no timeout for incomplete responses.
The timestamp of the message itself is not transmitted.

## Subscriptions

- **Removal is up to the application.** A subscription of a `MultiSubscriberStorage` is not removed
  when its connection closes. Call `removeSubscription` in `onClose`.
- **Delivery.** The future of `accept` completes once the data is stored. Updates are delivered afterwards,
  without waiting for the receivers.
- **Content.** Updates contain the data as it was written, not as it was stored:
  a sample without timestamp arrives without one.
- **Trimming.** An update starts at the deepest node which contains all of its data,
  so its path can be longer than the path of the write.
- **Deletions** are not reported.
- **Local filtering.** `RemoteObservable` also filters updates with the rules that it sent,
  so its receiver gets nothing before the first `subscribe`.
  Disable this with `limitReceptionToSubscription = false`.
- **`SubscriptionProxy`** forwards inclusions and deletions to the observed component, but no exclusions.
  Excluded data is still transmitted, and removed by the proxy.
- **Thread safety.** Components synchronize access to their rules. A `SubscriptionTree` that you use
  directly is not synchronized.

## Connections

### Layers

- Each layer registers itself as the only receiver of the layer below.
  Create **one** instance of each layer per connection. `SyncByteLengthFraming` in particular buffers data,
  and can't be shared.
- Data received before a receiver is set is kept, and delivered to the first receiver:

| Layer                                                     | Buffer           |
|:----------------------------------------------------------|:-----------------|
| `TcpSocketConnection`, `DecodedStream`, `DecodedConnection` | 1 MiB          |
| `DataMessageSplitter`                                     | 1024 messages    |
| `UdpConnection`                                           | None, frames are dropped |

- **Errors are silent by default.** Frames which can't be decoded are dropped, and failed transmissions are only logged.
  Pass a `Logger` to `apply(...)`, the TCP classes or `UdpSocket.setLogger` to see them.
- `send` also returns a failed future.

### Closing

- `onClose` holds **one** callback, each call replaces the previous one.
- Call `close()` on the top layer, which closes the layers below. Do this also in the `onClose` callback,
  if the connection was closed by the other side, to release the threads of the upper layers.

### TCP

- `TcpSocketServer` listens on all network interfaces, without encryption or authentication.
- Set up the layers in `onConnection`. The callback must not block, since no other connection is accepted meanwhile.
- `TcpSocketServer.stop()` doesn't close existing connections.

### UDP

- There is one `UdpConnection` for each remote address.
- Set the receiver (by applying the encoding) directly in `onConnection`, which runs on the receiving thread,
  before the first datagram is delivered.
- Datagrams over IPv4 can contain at most 65507 bytes. Lost or reordered datagrams are not detected.

## Threads and resources

- All operations return a `CompletableFuture`.
- Classes which extend `Actor` run their operations one after the other on their own thread:
  the storages `InMemoryStorage`, `CurrentStateStorage` and `MultiSubscriberStorage`,
  the connection layers, `TcpSocketConnection`, `RemoteDataForwarder` and `DataMessageSplitter`.
  Call `shutdown()` (or `close()` for connections) when done. The threads are daemon threads.
- Hosted components process messages concurrently on the common pool, so operations can be executed
  in a different order than the messages were received.
- Pushed data (`RemoteTransmitter`, `RemoteDataForwarder`) is passed to the receiver in order,
  without waiting for the receiver to finish.
- Set up `ProxyReceiver`, `ProxyProvider` and `ProxyStorage` before using them,
  their registrations are not synchronized.

## Limits

| Limit                          | Value                                                              |
|:-------------------------------|:-------------------------------------------------------------------|
| Frame payload                  | 65535 bytes, can be lowered                                        |
| Nesting, binary and protobuf   | 256 levels of trees, lists and maps together                       |
| Nesting, JSON                  | 256 levels of objects and arrays. Each level of children uses two  |
| `count`, `depth`, `id`         | `long`, larger received values are clamped                         |
| Timestamps                     | Range of `Instant`, values outside are clamped                     |

Nesting limits are checked when decoding, not when encoding.

## Logging

Loggers follow the [logging convention](https://github.com/DLR-RB/soil-documentation/blob/main/Docs/Use%20cases.md#logging).

| Logger                | Create with                    | Log level                                                    |
|:----------------------|:-------------------------------|:-------------------------------------------------------------|
| `DefaultLogger`       | `receiver.logger(level, path)` | Kept in the logger. Children copy it when they are created   |
| `HierarchicalLogger`  | `storage.logger(path)`         | Stored at the child node `level`, inherited from the parents, `warning` by default |

The node names are `trace`, `debug`, `info`, `warning` and `error`.
The warning level is `LogLevel.WARN` in Java. Version 1.6.0 and earlier name it `warn`, which is still recognized as a level.
`level` is not allowed as the name of a child of a `HierarchicalLogger`.
