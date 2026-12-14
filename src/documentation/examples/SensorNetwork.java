// This is the most complete example. It demonstrates a multi-client sensor network with:
//
// 1. A server that accepts multiple sensor clients (TCP or UDP)
// 2. Frame-based message framing for TCP (SyncByteLengthFraming)
// 3. Message encoding (JSON or CompactJsonEncoding)
// 4. Multiple sensor nodes reporting temperature/humidity data
// 5. A central monitoring client that requests data from the server
// 6. Message-based request/response pattern
// 7. Publish/subscribe for filtering data streams
// 8. Async data flow with CompletableFuture
//
// Run it from the repository root:
//   mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.SensorNetwork
//
// The example supports switching between transport protocols and encodings:
// - Transport.TCP / Transport.UDP  (line 68)
// - Encoding.JSON / Encoding.COMPACT_JSON  (line 72)

package de.dlr.soil.examples;

import de.dlr.soil.components.Connection;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.connection.HostedObservableStorage;
import de.dlr.soil.connection.RemoteObservableStorage;
import de.dlr.soil.connection.RemoteStorage;
import de.dlr.soil.storage.MultiSubscriberStorage;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.interfaces.udp.UdpSocket;
import de.dlr.soil.interfaces.tcp.TcpSocketClient;
import de.dlr.soil.interfaces.tcp.TcpSocketServer;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.stream.StreamConnection;
import de.dlr.soil.subscriptions.StorageSubscription;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Data hierarchy:
 *   sensors/
 *     ├── outside/temperature  (Temperature readings)
 *     ├── inside/temperature   (Temperature readings)
 *     └── basement/humidity    (Humidity readings)
 *
 * Note: The humidity readings are stored at path "sensors/basement/humidity",
 * so they appear as child nodes when requesting data from "sensors" with depth >= 2.
 */
public class SensorNetwork {

    private static final String HOST = "localhost";
    private static final int PORT = 9999;

    // The transport protocol used for the whole example.
    // Switching this in main changes every component protocol (server + all clients).
    public enum Transport { TCP, UDP }

    // The message encoding used for the whole example.
    // Switching this in main changes every component encoding (server + all clients).
    public enum Encoding { JSON, COMPACT_JSON }

    // Shared server state for multiple connections
    static class Server {
        final Transport transport;
        final Encoding encoding;
        final InMemoryStorage sharedStorage;
        private TcpSocketServer tcpServer;   // used when transport == TCP
        private UdpSocket udpServer;         // used when transport == UDP

        Server(Transport transport, Encoding encoding, int port) throws java.net.SocketException {
            this.transport = transport;
            this.encoding = encoding;
            // A single shared storage for all connections.
            this.sharedStorage = new InMemoryStorage();
            // Each connection gets its own subscription to the shared storage.
            MultiSubscriberStorage subscribers = new MultiSubscriberStorage(sharedStorage);

            if (transport == Transport.TCP) {
                // TCP: listen on a fixed port, accept incoming streams.
                tcpServer = new TcpSocketServer(port);
                // Each incoming stream is wrapped with framing + JSON encoding.
                // A single HostedObservableStorage is attached to that connection:
                //   - DATA        -> sharedStorage (and, via the observable, to subscribers)
                //   - REQUEST     -> sharedStorage, answered with a DATA tree
                //   - SUBSCRIPTION -> the shared observable
                // This hosts the storage and observable over ONE connection, so there is no
                // second DecodedConnection competing for the underlying stream, and the
                // request/response handling never .join()s its own actor thread.
                tcpServer.onConnection(stream -> {
                    MessageConnection connection = toMessageConnectionTcp(stream, encoding);
                    hostSharedStorage(connection, subscribers);
                });

                tcpServer.start();
                int listening = tcpServer.waitForPort();
                logMessage("[server] started, listening on port " + listening);
            } else {
                // UDP: bind on construction (no waitForPort needed). New incoming
                // connections are delivered lazily by the receive loop.
                udpServer = new UdpSocket(port);
                udpServer.onConnection(conn -> {
                    // UdpConnection is already a FrameConnection, so framing is unnecessary.
                    MessageConnection connection = toMessageConnectionUdp(conn, encoding);
                    hostSharedStorage(connection, subscribers);
                });
                logMessage("[server] started, listening on port " + port);
            }
        }

        // Attach the shared storage to a single connection, with its own subscription.
        private void hostSharedStorage(MessageConnection connection, MultiSubscriberStorage subscribers) {
            // HostedObservableStorage handles data, requests and subscription messages
            // of the connection.
            StorageSubscription subscription = subscribers.createSubscription();
            new HostedObservableStorage(subscription, connection);

            connection.onClose(() -> {
                subscribers.removeSubscription(subscription);
                logMessage("[server] connection closed");
            });
            logMessage("[server] connection opened");
        }

        void stop() {
            logMessage("[server] stopping...");
            if (transport == Transport.TCP) {
                tcpServer.stop();
            } else {
                udpServer.close();
            }
            logMessage("[server] stopped");
        }

        void logMessage(String msg) {
            System.out.println(msg);
        }
    }

    static MessageConnection toMessageConnectionTcp(StreamConnection stream, Encoding encoding) {
        // TCP is a byte stream, so framing + encoding are both applied.
        MessageEncoding encoded = encoding == Encoding.JSON
            ? new JsonEncoding()
            : new CompactJsonEncoding();
        return stream.apply(new SyncByteLengthFraming()).apply(encoded);
    }

    static MessageConnection toMessageConnectionUdp(FrameConnection stream, Encoding encoding) {
        // UDP is message-oriented: the frame already has a boundary,
        // so only the encoding layer is applied (no SyncByteLengthFraming).
        MessageEncoding encoded = encoding == Encoding.JSON
            ? new JsonEncoding()
            : new CompactJsonEncoding();
        return stream.apply(encoded);
    }

    // Sensor client - simulates a sensor device sending readings
    // ================================================
    static class SensorClient {
        final String name;
        final MessageConnection connection;
        final RemoteStorage remote;
        final UdpSocket udpSocket;

        SensorClient(String name, Transport transport, Encoding encoding, String host, int port) throws Exception {
            this.name = name;
            // TCP: a TcpSocketClient yields a StreamConnection (framing + encoding chain).
            // UDP: a UdpSocket yields a FrameConnection (encoding only, no framing).
            // The UDP socket is owned by the client, and closed together with the connection
            this.udpSocket = transport == Transport.UDP ? new UdpSocket(0) : null;
            Connection raw = transport == Transport.TCP
                ? new TcpSocketClient(host, port).connect()
                : udpSocket.connect(host, port);
            this.connection = transport == Transport.TCP
                ? toMessageConnectionTcp((StreamConnection) raw, encoding)
                : toMessageConnectionUdp((FrameConnection) raw, encoding);
            this.remote = new RemoteStorage(connection);
            System.out.println("[" + name + "] connected to server");
        }

        // Send a temperature reading
        CompletableFuture<Void> sendTemperature(Path path, double value, Instant timestamp) {
            return remote.accept(Value.of(value), path, timestamp)
                .thenRun(() -> System.out.println("[" + name + "] sent temp: " + value + " @ " + timestamp))
                .exceptionally(e -> {
                    System.err.println("[" + name + "] failed to send: " + e.getMessage());
                    return null;
                });
        }

        // Request historical data
        CompletableFuture<SampleTree> requestHistory(Path path) {
            System.out.println("[" + name + "] requesting history for " + path);
            return remote.tree(path, null, null, null, null)
                .orTimeout(5, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    System.err.println("[" + name + "] request failed: " + ex.getMessage());
                    return null;
                });
        }

        // Request data with depth (get children)
        CompletableFuture<SampleTree> requestWithDepth(Path path, long depth) {
            System.out.println("[" + name + "] requesting history with depth=" + depth + " for " + path);
            return remote.tree(path, null, null, depth, null)
                .orTimeout(5, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    System.err.println("[" + name + "] request failed: " + ex.getMessage());
                    return null;
                });
        }

        void close() {
            remote.shutdown();
            connection.close();
            if (udpSocket != null) {
                udpSocket.close();
            }
            System.out.println("[" + name + "] disconnected");
        }
    }

    // Subscriber client - demonstrates publish/subscribe functionality
    // ================================================
    static class SubscriberClient {
        final String name;
        final MessageConnection connection;
        final RemoteObservableStorage remote;
        final UdpSocket udpSocket;

        SubscriberClient(String name, Transport transport, Encoding encoding, String host, int port, Receiver receiver) throws Exception {
            this.name = name;
            // TCP: a TcpSocketClient yields a StreamConnection (framing + encoding chain).
            // UDP: a UdpSocket yields a FrameConnection (encoding only, no framing).
            // The UDP socket is owned by the client, and closed together with the connection
            this.udpSocket = transport == Transport.UDP ? new UdpSocket(0) : null;
            Connection raw = transport == Transport.TCP
                ? new TcpSocketClient(host, port).connect()
                : udpSocket.connect(host, port);
            this.connection = transport == Transport.TCP
                ? toMessageConnectionTcp((StreamConnection) raw, encoding)
                : toMessageConnectionUdp((FrameConnection) raw, encoding);
            // RemoteObservableStorage handles subscription filtering automatically
            this.remote = new RemoteObservableStorage(connection, true); // limitReceptionToSubscription = true
            remote.setReceiver(receiver).join();
            System.out.println("[" + name + "] connected to server");
        }

        // Subscribe to a path
        void subscribeTo(Path path, Long depth) {
            System.out.println("[" + name + "] subscribing to " + path + (depth != null ? " (depth=" + depth + ")" : ""));
            remote.subscribe(path, depth).join();
        }

        // Unsubscribe from a path
        void unsubscribe(Path path, Long depth) {
            System.out.println("[" + name + "] unsubscribing from " + path + (depth != null ? " (depth=" + depth + ")" : ""));
            remote.unsubscribe(path, depth).join();
        }

        void close() {
            connection.close();
            if (udpSocket != null) {
                udpSocket.close();
            }
            System.out.println("[" + name + "] disconnected");
        }
    }

    // Test subscriber that counts the received updates
    static class DataCounterReceiver implements Receiver {
        private int count = 0;
        private final String name;

        DataCounterReceiver(String name) {
            this.name = name;
        }

        @Override
        public synchronized CompletableFuture<Void> accept(SampleTree tree, Path path) {
            count += 1;
            System.out.println("[" + name + "] received path=" + path
                + " samples=" + tree.samples().size() + " (total: " + count + ")");
            notifyAll();
            return CompletableFuture.completedFuture(null);
        }

        synchronized int getCount() {
            return count;
        }

        // Wait until at least the expected number of updates was received
        synchronized void await(int expected, Duration timeout) throws InterruptedException {
            long end = System.nanoTime() + timeout.toNanos();
            while (count < expected) {
                long remaining = (end - System.nanoTime()) / 1_000_000;
                if (remaining <= 0) {
                    System.out.println("[WARNING] Timeout waiting for data");
                    return;
                }
                wait(remaining);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        // One switch controls the transport for every component in this example.
        // Change this to Transport.UDP to run the whole example over UDP.
        Transport transport = Transport.TCP;

        // One switch controls the message encoding for every component.
        // Change this to Encoding.COMPACT_JSON to send smaller messages.
        Encoding encoding = Encoding.JSON;

        // Start the server
        Server server = new Server(transport, encoding, PORT);
        List<SensorClient> sensors = new ArrayList<>();
        SensorClient monitor = null;
        SubscriberClient subscriber = null;

        try {
            // Create sensor clients
            var sensorConfigs = List.of(
                new SensorConfig("sensor-temperature-outside", Path.of("sensors", "outside", "temperature"), 18.0, 4.0),
                new SensorConfig("sensor-temperature-inside", Path.of("sensors", "inside", "temperature"), 21.5, 1.0),
                new SensorConfig("sensor-humidity-basement", Path.of("sensors", "basement", "humidity"), 53.0, 4.0)
            );

            Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
            Random random = new Random(42); // Fixed seed for reproducibility

            // Initialize all sensors first
            for (SensorConfig config : sensorConfigs) {
                sensors.add(new SensorClient(config.name, transport, encoding, HOST, PORT));
            }

            // Simulate sensors sending data
            System.out.println("\n=== Simulating sensor devices ===");
            CompletableFuture.allOf(sensors.stream()
                .flatMap(sensor -> {
                    int idx = sensors.indexOf(sensor);
                    SensorConfig config = sensorConfigs.get(idx);
                    CompletableFuture<?>[] futures = new CompletableFuture[5];
                    for (int i = 0; i < 5; i++) {
                        double value = config.base + random.nextDouble() * config.variation;
                        futures[i] = sensor.sendTemperature(config.path, value, t0.plus(Duration.ofMinutes(i * 10)));
                    }
                    return List.of(futures).stream();
                })
                .toArray(CompletableFuture[]::new)
            ).join();

            // Monitor client requests data from server
            // ================================================
            System.out.println("\n=== Monitor requesting data ===");
            monitor = new SensorClient("monitor", transport, encoding, HOST, PORT);

            // Request outside temperature history
            SampleTree outsideTemp = monitor.requestHistory(Path.of("sensors", "outside", "temperature")).join();
            printSamples(outsideTemp, "[monitor] Received outside temperature data:");

            // Request inside temperature history
            SampleTree insideTemp = monitor.requestHistory(Path.of("sensors", "inside", "temperature")).join();
            printSamples(insideTemp, "[monitor] Received inside temperature data:");

            // Request all data under sensors with depth=3 to see the full hierarchy.
            // Note: depth=3 is needed because [sensors] has no samples itself, only its
            // children ([outside], [inside], [basement]) and their children ([temperature], [humidity]).
            // With depth=3, we get: sensors -> [outside/inside/basement] -> [temperature/humidity].
            SampleTree sensorTree = monitor.requestWithDepth(Path.of("sensors"), 3).join();
            printSensorTree(sensorTree);

            // Publish/Subscribe Demo
            System.out.println("\n=== Publish/Subscribe Demo ===");
            System.out.println("This demonstrates how subscribers can filter data streams");
            System.out.println("by subscribing to specific paths.\n");

            DataCounterReceiver receiverTemp = new DataCounterReceiver("subscriber-temp");

            subscriber = new SubscriberClient("subscriber-temp", transport, encoding, HOST, PORT, receiverTemp);

            // Subscribe to all sensor data under "sensors" (full subtree)
            subscriber.subscribeTo(Path.of("sensors"), null);

            // UDP is unreliable: there is no handshake, so a subscription message and the
            // first data packets can race. Give the server a moment to activate the
            // subscription before we send the test data it should start delivering.
            Thread.sleep(300);

            // Send temperature data - these should be received
            System.out.println("\n[server] Sending temperature data...");
            Instant t1 = Instant.parse("2020-01-01T01:00:00Z");
            CompletableFuture<Void> tempFutures = CompletableFuture.allOf(
                sensors.get(0).sendTemperature(Path.of("sensors", "outside", "temperature"), 19.5, t1.plus(Duration.ofMinutes(10))),
                sensors.get(1).sendTemperature(Path.of("sensors", "inside", "temperature"), 22.0, t1.plus(Duration.ofMinutes(12)))
            );
            tempFutures.join();

            receiverTemp.await(2, Duration.ofSeconds(2));

            // The subscriber should have received these readings (2 temperature updates)
            int tempCount = receiverTemp.getCount();
            System.out.println("\n[subscriber-temp] Total readings received: " + tempCount);

            // Now send humidity data - this should ALSO be received (full subtree subscription)
            System.out.println("\n[server] Sending humidity data @ " + System.nanoTime() + "...");
            sensors.get(2).sendTemperature(Path.of("sensors", "basement", "humidity"), 55.0, t1.plus(Duration.ofMinutes(15))).join();

            receiverTemp.await(3, Duration.ofSeconds(2));

            int finalCount = receiverTemp.getCount();
            System.out.println("[subscriber-temp] Total readings after humidity send: " + finalCount);

            // Demonstrate exclusion - exclude humidity from subscription
            System.out.println("\n[subscriber-temp] Excluding humidity from subscription...");
            subscriber.unsubscribe(Path.of("sensors", "basement", "humidity"), null);

            // Wait a bit for the unsubscribe to propagate, then send humidity data - should NOT be received
            System.out.println("\n[server] Sending more humidity data (excluded)...");
            Thread.sleep(200);  // Brief delay to ensure unsubscribe processed
            sensors.get(2).sendTemperature(Path.of("sensors", "basement", "humidity"), 56.0, t1.plus(Duration.ofMinutes(20))).join();
            Thread.sleep(300);  // Brief wait for any delayed updates

            int afterExclusionCount = receiverTemp.getCount();
            System.out.println("[subscriber-temp] Total after humidity exclusion: " + afterExclusionCount);

            if (afterExclusionCount == finalCount) {
                System.out.println("[SUCCESS] Humidity data was correctly filtered (excluded from subscription)!");
            } else {
                System.out.println("[NOTE] subscriber received excluded humidity data");
            }

            // Demonstrate unsubscribe (full removal)
            System.out.println("\n[subscriber-temp] Unsubscribing from all sensor data...");
            subscriber.unsubscribe(Path.of("sensors"), null);

            // Wait for unsubscribe to propagate
            Thread.sleep(200);

            // Now send more data - should not be received
            System.out.println("\n[server] Sending more data after unsubscribe...");
            sensors.get(0).sendTemperature(Path.of("sensors", "outside", "temperature"), 18.0, t1.plus(Duration.ofMinutes(25))).join();
            Thread.sleep(300);  // Brief wait for any delayed updates

            int postUnsubscribeCount = receiverTemp.getCount();
            System.out.println("[subscriber-temp] Total after unsubscribe: " + postUnsubscribeCount);

        } finally {
            // Cleanup: close clients first, then stop server
            System.out.println("\n=== Cleaning up connections ===");
            if (monitor != null) monitor.close();
            if (subscriber != null) subscriber.close();
            for (SensorClient sensor : sensors) {
                sensor.close();
            }
            server.stop();
        }
    }

    private static void printSamples(SampleTree tree, String header) {
        if (tree != null && !tree.samples().isEmpty()) {
            System.out.println(header);
            for (Sample sample : tree.samples()) {
                System.out.println("  " + sample.value() + " @ " + sample.timestamp());
            }
        }
    }

    private static void printSensorTree(SampleTree tree) {
        if (tree == null) return;
        System.out.println("\n[monitor] Received sensor data (depth=3):");
        System.out.println(tree.fullContentDescription());
    }

    // Helper class for sensor configuration
    private static class SensorConfig {
        final String name;
        final Path path;
        final double base;
        final double variation;

        SensorConfig(String name, Path path, double base, double variation) {
            this.name = name;
            this.path = path;
            this.base = base;
            this.variation = variation;
        }
    }
}