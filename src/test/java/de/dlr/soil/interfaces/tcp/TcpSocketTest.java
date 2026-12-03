package de.dlr.soil.interfaces.tcp;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import de.dlr.soil.components.ObservableStorage;
import de.dlr.soil.connection.HostedObservableStorage;
import de.dlr.soil.connection.RemoteObservableStorage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.debug.PrintReceiver;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.log.LogLevel;
import de.dlr.soil.log.Logger;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.storage.ObservingStorage;
import de.dlr.soil.utils.TestStorage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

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
        server.onConnection(serverHandler);
        assertTrue(server.start());
        int port = server.waitForPort();
        assertTrue(port >= 0);

        Thread.sleep(1000);

        Path path = new Path("a", "b", "c");

        try {
            TcpSocketClient client = new TcpSocketClient("localhost", port);
            TcpSocketConnection socket = client.connect();
            MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            RemoteObservableStorage remote = new RemoteObservableStorage(conn);
            remote.accept(Value.of(123), path).join();

            assertTrue(serverHandler.storage.waitForWrite());
            serverHandler.storage.resetWaiting();
            socket.close(); // also invokes shutdown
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
            TcpSocketConnection socket = client.connect();
            MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            RemoteObservableStorage remote = new RemoteObservableStorage(conn);
            SampleTree tree = remote.currentTree(path, 0L).join();

            assertFalse(tree.samples().isEmpty());

            Sample f = tree.samples().getFirst();
            assertEquals(f.value(), Value.of(123));

            socket.close(); // also invokes shutdown
        } catch (IOException e) {
            fail("Failed to create client or write: " + e);
        }

        assertTrue(server.stop());
        serverHandler.shutdown();
    }

    @Test
    void messagesSentBeforeTheServerSetsUpTheConnectionAreDelivered() throws IOException, InterruptedException {
        // The client may send messages right after connecting, while the server still sets up the connection
        TcpSocketServer server = new TcpSocketServer(0);
        TestServer serverHandler = new TestServer();
        server.onConnection(connection -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            serverHandler.accept(connection);
        });
        assertTrue(server.start());
        int port = server.waitForPort();
        assertTrue(port >= 0);

        Path path = new Path("a", "b", "c");
        TcpSocketClient client = new TcpSocketClient("localhost", port);
        TcpSocketConnection socket = client.connect();
        MessageConnection conn = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
        RemoteObservableStorage remote = new RemoteObservableStorage(conn);
        remote.accept(Value.of(123), path).join();

        assertTrue(serverHandler.storage.waitForWrite(), "The message sent before the setup of the server was lost");
        List<Sample> samples = serverHandler.storage.samples(path).join();
        assertEquals(1, samples.size());
        assertEquals(Value.of(123), samples.getFirst().value());

        socket.close();
        assertTrue(server.stop());
        serverHandler.shutdown();
    }

    @Test
    void testMultipleMessagesInterleaving() throws IOException, InterruptedException {
        PrintReceiver printer = new PrintReceiver();
        Logger logger = printer.logger(LogLevel.DEBUG, Path.of());
        TcpSocketServer server = new TcpSocketServer(0);
        TestServer serverHandler = new TestServer();
        server.onConnection(serverHandler);

        assertTrue(server.start());
        int port = server.waitForPort();
        assertTrue(port >= 0);

        Thread.sleep(1000);

        TcpSocketClient client = new TcpSocketClient("localhost", port);
        TcpSocketConnection socket = client.connect();
        MessageConnection connectionToServer = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());

        Thread.sleep(1000);

        TcpSocketConnection serverSocket = serverHandler.getMostRecentConnection();
        assertNotNull(serverSocket);
        MessageConnection connectionToClient = serverSocket
            .apply(new SyncByteLengthFraming(), logger)
            .apply(new JsonEncoding(), logger);

        ReceptionCounter counter = new ReceptionCounter();
        connectionToClient.setReceiver(counter).join();

        connectionToServer.accept(Value.of("Some very long string that takes a while to send so that the messages may overlap"), Path.of("some", "longer", "path"));
        connectionToServer.accept(Value.of("More text to test"), Path.of("another", "path"));
        connectionToServer.accept(Value.of(123L), Path.of("some", "number"));
        connectionToServer.accept(Value.of("Even more"), Path.of("more"));

        assertTrue(server.stop());
        socket.close();
        serverHandler.shutdown();
    }

    @Test
    void testOnCloseCallback() throws IOException, InterruptedException {
        TcpSocketServer server = new TcpSocketServer(0);
        TestServer serverHandler = new TestServer();
        server.onConnection(serverHandler);

        assertTrue(server.start());
        int port = server.waitForPort();
        assertTrue(port >= 0);

        TcpSocketClient client = new TcpSocketClient("localhost", port);
        TcpSocketConnection socket = client.connect();
        MessageConnection connectionToServer = socket
                .apply(new SyncByteLengthFraming())
                .apply(new JsonEncoding());

        Thread.sleep(1000);

        TcpSocketConnection serverSocket = serverHandler.getMostRecentConnection();
        assertNotNull(serverSocket);
        MessageConnection connectionToClient = serverSocket
                .apply(new SyncByteLengthFraming())
                .apply(new JsonEncoding());

        AtomicBoolean didCloseClientSide = new AtomicBoolean(false);
        assertTrue(connectionToClient.isOpen());
        connectionToServer.onClose(() -> didCloseClientSide.set(true));

        AtomicBoolean didCloseServerSide = new AtomicBoolean(false);
        assertTrue(connectionToServer.isOpen());
        connectionToClient.onClose(() -> didCloseServerSide.set(true));

        connectionToClient.close();
        Thread.sleep(100);
        assertTrue(didCloseClientSide.get());
        assertFalse(connectionToServer.isOpen());

        assertTrue(didCloseServerSide.get());
        assertFalse(connectionToClient.isOpen());

        assertTrue(server.stop());

        socket.close();
        serverSocket.close();
        serverHandler.shutdown();
    }
}

class ReceptionCounter implements MessageReceiver {

    volatile int counter = 0;

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        counter += 1;
        return CompletableFuture.completedFuture(null);
    }
}

class TestServer implements Consumer<TcpSocketConnection> {

    final TestStorage storage;

    private final List<TcpSocketConnection> clients;

    private final List<HostedObservableStorage> storages;

    TestServer() {
        storage = new TestStorage();
        clients = new ArrayList<>();
        storages = new ArrayList<>();
    }

    void shutdown() {
        storage.shutdown();
        for (TcpSocketConnection client : clients) {
            client.close();
        }
    }

    @Override
    public void accept(TcpSocketConnection connection) {
        MessageConnection messageConnection = connection.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
        ObservableStorage observableStorage = new ObservingStorage(storage);
        HostedObservableStorage clientConnection = new HostedObservableStorage(observableStorage, messageConnection);
        storages.add(clientConnection);
        clients.add(connection);
    }

    @Nullable TcpSocketConnection getMostRecentConnection() {
        if (clients.isEmpty()) {
            return null;
        }
        return clients.getLast();
    }
}
