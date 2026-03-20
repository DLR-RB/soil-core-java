package soil.transport;

import org.junit.jupiter.api.Test;

import soil.components.ObservableStorage;
import soil.connection.HostedObservableStorage;
import soil.connection.RemoteObservableStorage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.socket.TcpSocketClient;
import soil.socket.TcpSocketServer;
import soil.socket.TcpSocketServer.ConnectionHandler;
import soil.socket.SocketStreamConnection;
import soil.storage.ObservingStorage;
import soil.stream.SyncByteLengthFraming;
import soil.transport.json.JsonEncoding;
import soil.utils.TestStorage;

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
    void testRemoteStorageWriteRead() throws IOException, InterruptedException {
        TcpSocketServer server = new TcpSocketServer(0);
        TestServer serverHandler = new TestServer();
        assertTrue(server.start(serverHandler));
        int port = server.waitForPort();
        assertTrue(port >= 0);

        Thread.sleep(1000);

        Path path = new Path("a", "b", "c");

        try {
            TcpSocketClient client = new TcpSocketClient("localhost", port);
            SocketStreamConnection socket = client.connect();
            MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            RemoteObservableStorage remote = new RemoteObservableStorage(conn);
            remote.receive(Value.of(123), path).join();

            assertTrue(serverHandler.storage.waitForWrite());
            serverHandler.storage.resetWaiting();
            socket.close();
        } catch (IOException e) {
            fail("Failed to create client or write: " + e);
        }

        // Check that it's in the storage
        {
            List<Sample> samples = serverHandler.storage.samples(path).join();
            assertNotNull(samples);
            assertFalse(samples.isEmpty());
            assertEquals(samples.getFirst().value(), Value.of(123));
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

            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }

        try {
            server.stop();
        } catch (IOException e) {
            fail("Failed to create client or read: " + e);
        }
    }
}

class TestServer implements ConnectionHandler {

    final TestStorage storage;

    private List<SocketStreamConnection> clients;

    private List<HostedObservableStorage> storages;

    TestServer() {
        storage = new TestStorage();
        clients = new ArrayList<>();
        storages = new ArrayList<>();
    }

    @Override
    public void onConnection(SocketStreamConnection connection) {
        MessageConnection messageConnection = connection.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
        ObservableStorage observableStorage = new ObservingStorage(storage);
        HostedObservableStorage clientConnection = new HostedObservableStorage(observableStorage, messageConnection);
        storages.add(clientConnection);
        clients.add(connection);
    }

    SocketStreamConnection getMostRecentConnection() {
        if (clients.isEmpty()) {
            return null;
        }
        return clients.getLast();
    }
}
