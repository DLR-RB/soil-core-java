// Two components talking to each other: a server hosts a storage, and a client writes to it,
// reads from it, and subscribes to changes. Everything runs in one process over TCP on localhost.
//
// Run it from the repository root:
//   mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.Quickstart

package de.dlr.soil.examples;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.connection.HostedObservableStorage;
import de.dlr.soil.connection.RemoteObservableStorage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.interfaces.tcp.TcpSocketClient;
import de.dlr.soil.interfaces.tcp.TcpSocketServer;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.storage.MultiSubscriberStorage;
import de.dlr.soil.stream.StreamConnection;
import de.dlr.soil.subscriptions.StorageSubscription;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class Quickstart {

    // A connection is built from layers: bytes (TCP) -> frames -> messages (here: JSON).
    // Both sides must use the same layers.
    static MessageConnection messages(StreamConnection stream) {
        return stream.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
    }

    public static void main(String[] args) throws Exception {
        // ----- Server: hosts a storage -----

        InMemoryStorage data = new InMemoryStorage();
        // Lets several connections share the data, each with its own subscription
        MultiSubscriberStorage shared = new MultiSubscriberStorage(data);

        TcpSocketServer server = new TcpSocketServer(0); // 0: any free port
        server.onConnection(stream -> {
            MessageConnection connection = messages(stream);
            StorageSubscription subscription = shared.createSubscription();
            new HostedObservableStorage(subscription, connection);
            connection.onClose(() -> shared.removeSubscription(subscription));
        });
        server.start();

        // ----- Client: uses the storage as if it were local -----

        MessageConnection connection = messages(new TcpSocketClient("localhost", server.waitForPort()).connect());
        RemoteObservableStorage remote = new RemoteObservableStorage(connection);

        // Subscribe: the receiver is called for every new value below "room"
        CompletableFuture<Value> update = new CompletableFuture<>();
        Receiver receiver = (tree, path) -> {
            Sample sample = tree.newestSample();
            System.out.println("Update for " + path + ": " + (sample == null ? tree : sample.value()));
            if (sample != null) {
                update.complete(sample.value());
            }
            return CompletableFuture.completedFuture(null);
        };
        remote.setReceiver(receiver).join();
        remote.subscribe(Path.of("room"), null).join();
        // SOIL has no acknowledgements: join() only means that the message was sent.
        // Give the server a moment to apply the subscription before writing.
        Thread.sleep(200);

        // Write. Since the client is subscribed to this path, it receives its own value back.
        Path temperature = Path.of("room", "temperature");
        remote.acceptCurrent(Value.of(21.5), temperature).join();
        update.get(5, TimeUnit.SECONDS); // The update also shows that the server has stored the value

        // Read the current value
        SampleTree result = remote.currentTree(temperature, 0L).get(5, TimeUnit.SECONDS);
        System.out.println("Current value: " + result.newestSample());

        // Clean up
        connection.close();
        server.stop();
        data.shutdown();
        shared.shutdown();
    }
}
