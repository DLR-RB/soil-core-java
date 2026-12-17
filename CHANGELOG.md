# CHANGELOG

## 1.7.0 - Unreleased

- Protobuf encoding of messages and values (`de.dlr.soil.encoding.protobuf.ProtobufEncoding`)
- The JSON and binary encodings clamp timestamps outside of the range of `Instant`, instead of rejecting them
- `Timestamp.fromUnixClamped()` to decode timestamps in other encodings
- **Breaking:** The warning log level is named `warning`, as in the specification and other implementations,
  so log entries are written to the child node `warning` instead of `warn`. `LogLevel.from` still accepts `warn`
- **Breaking:** `Sample.equals` compares timestamps exactly (with microsecond precision),
  instead of treating timestamps up to 1 ms apart as equal
- Fixed `hashCode` of `Sample` and `Value.DataValue` not matching `equals`
- Fixed `MultiDistributor` not allowing changes to receivers passed to the constructor. The list is now copied
- The JSON encodings reject `null` as a path value, instead of decoding an empty path
- Fixed subscription rules getting lost when they are changed concurrently
- Fixed `ProxyProvider` dropping data between mounted providers, returning data below the requested depth,
  and missing nodes of mounted providers for a `count` of 0
- Fixed `ProxyStorage` not forwarding deletions with a depth to storages along the requested path
- New `HelloSoil` example, a minimal introduction to sending and receiving data
- New `Quickstart` and `OwnComponent` examples, and a restructured guide
- The examples are compiled and run as part of the tests, and can be run with `mvn test-compile exec:java`
- Fixed examples: `Library` hid samples without timestamps, `SensorNetwork` shared one subscription between
  all connections, and didn't wait for all updates

## 1.6.0

- **Breaking:** Java packages moved from `soil.*` to `de.dlr.soil.*`; imports of existing code must be updated
- Maven coordinates are now `de.dlr.gsoc.mcds.soil:soil-core`, and the project metadata required for Maven Central was added
- New binary encoding (`BinaryEncoding`)
- New value encodings (`ValueEncoding`) for JSON, compact JSON and binary
- Rewritten JSON decoding following the specification (UTF-8, unknown fields, NaN/infinity,
  booleans, integer clamping, strict syntax); errors are reported as `DecodingException`
- Samples without timestamp are sorted as "end of time"
- Timestamps of samples, messages and query bounds have microsecond precision, so that they survive
  encoding round trips
- A node holds only one sample per timestamp: newer samples replace older ones, and the last sample
  in a message wins
- Samples without a start are returned newest first, so that a `count` of 1 requests the current value
- Requests with a `count` of 0 return the nodes without samples
- Deletions have a `count` (`Storage.delete` and `Message.delete` take a new parameter), which is applied
  per node in the order of requests. Deletion messages have no `id`
- Removed acknowledgements (`Message.acknowledge`): Only requests have responses, and every request
  is answered with at least one message that has a `count`, also without an `id`
- Data messages with an `id` that doesn't belong to an outstanding request (e.g. late responses) are dropped.
  Data that is not a response is split into independent messages, so `RemoteDataCollector` and
  `IncompleteReceivedTree` were replaced by `RemoteDataForwarder`, and `RemoteTransmitter` has no batch timeout
- Path components, child names and map keys that are Unicode-equivalent are treated as equal
- Data received before a receiver is set on a stream or message connection is kept (up to 1 MiB) and delivered to the first receiver, so that messages sent right after connecting are not lost
- `currentSample`, `currentTree` and the current value of nodes return the newest sample (a `count` of 1 without
  start and end), independent of the clock of the component
- Fixed requests to a remote storage blocking a thread of the common pool until their timeout
- Fixed deletion and request depth handling in storages and subscriptions
- Fixed subscription rule evaluation with multiple depths
- Fixed empty responses and acknowledgements being dropped by `DataMessageSplitter`
- Fixed framing losing data at chunk boundaries and for large inputs
- Fixed deadlock when receivers wait for replies on the same connection
- More robust TCP and UDP connections, actors and loggers
- Many more tests

## 1.5.0

- New List and Map values
- Updated JSON Encoding

## 1.4.0

- Improved JSON encoding
- Added proxy components
- Consolidated tree implementations
- Bug fixes
- More tests

## 1.3.0

- Improved JSON decoding for unicode strings
- New component MultiSubscriberStorage
- Small fixes and improvements

## 1.2.0

- Add UDP connections
- Improve TCP connections
- Restructure files
- Better comments

## 1.1.0

- Align API with other languages (receive() -> accept())
- Move files to align with other languages
- Add distributor interfaces
- More tests
- Add message splitter
- Smaller bug fixes

## 1.0.0

First release with most features implemented
