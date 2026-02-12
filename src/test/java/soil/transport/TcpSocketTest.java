package soil.transport;

import org.junit.jupiter.api.Test;

import soil.components.ObservableStorage;
import soil.components.Storage;
import soil.connection.HostedObservableStorage;
import soil.connection.RemoteObservableStorage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.socket.TcpSocketClient;
import soil.socket.TcpSocketServer;
import soil.socket.TcpSocketServer.ConnectionHandler;
import soil.socket.TcpSocketClient.SocketStreamConnection;
import soil.storage.InMemoryStorage;
import soil.storage.ObservingStorage;
import soil.stream.StreamConnection;
import soil.stream.SyncByteLengthFraming;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public class TcpSocketTest {

    @Test
    void testRemoteStorageWriteRead() {
        int port = 0;

        TcpSocketServer server = new TcpSocketServer(port);
        TestServer serverHandler = new TestServer();

        Thread.startVirtualThread(() -> {
            try {
                server.start(serverHandler);
            } catch (IOException e) {
                fail("Failed to start server: " + e);
            }
        });

        // Wait for server to start
        {
            int tries = 50;
            while (tries > 0) {
                tries -= 1;
                try {
                    Thread.sleep(200);
                    port = server.getLocalPort();
                    break;
                } catch (IllegalStateException e) {

                } catch (InterruptedException e) {

                }
            }
            assertTrue(tries > 0);
        }

        Path path = new Path("a", "b", "c");

        try {
            TcpSocketClient client = new TcpSocketClient("localhost", port);
            SocketStreamConnection socket = client.connect();
            MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            RemoteObservableStorage remote = new RemoteObservableStorage(conn);

            remote.receive(Value.of(123), path).join();

            socket.shutdown();
        } catch (IOException e) {
            fail("Failed to create client or write: " + e);
        }

        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            fail("Failed to wait: " + e);
        }

        // Check that its in the storage
        {
            Sample sample = serverHandler.storage.currentSample(path).join();
            assertNotNull(sample);
            assertEquals(sample.value(), Value.of(123));
        }

        try {
            TcpSocketClient client = new TcpSocketClient("localhost", port);
            SocketStreamConnection socket = client.connect();
            MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            RemoteObservableStorage remote = new RemoteObservableStorage(conn);
            SampleTree tree = remote.currentTree(path, 0l).join();

            assertFalse(tree.samples().isEmpty());

            Sample f = tree.samples().getFirst();
            assertEquals(f.value(), Value.of(123));

            socket.shutdown();
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println("Shutting down server");
        try {
            server.stop();
        } catch (IOException e) {
            fail("Failed to create client or read: " + e);
        }
    }
}

class TestServer implements ConnectionHandler {

    final Storage storage;

    private List<HostedObservableStorage> clients;

    TestServer() {
        storage = new InMemoryStorage();
        clients = new ArrayList<>();
    }

    @Override
    public void onConnection(StreamConnection connection) {
        MessageConnection messageConnection = connection.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
        ObservableStorage observableStorage = new ObservingStorage(storage);
        HostedObservableStorage clientConnection = new HostedObservableStorage(observableStorage, messageConnection);
        clients.add(clientConnection);
    }
}
