package de.dlr.soil.interfaces;

import org.junit.jupiter.api.Test;

import de.dlr.soil.interfaces.tcp.TcpSocketClient;
import de.dlr.soil.interfaces.tcp.TcpSocketConnection;
import de.dlr.soil.interfaces.tcp.TcpSocketServer;
import de.dlr.soil.interfaces.udp.UdpConnection;
import de.dlr.soil.interfaces.udp.UdpSocket;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.DatagramSocket;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Robustness tests for the TCP and UDP transports.
 */
class TransportRobustnessTests {

    private static void waitUntil(java.util.function.BooleanSupplier condition, String description) {
        long deadline = System.currentTimeMillis() + 5000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timeout waiting for: " + description);
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    // MARK: TCP

    @Test
    void tcpBytesReceivedBeforeReceiverIsSetAreDelivered() throws IOException {
        TcpSocketServer server = new TcpSocketServer(0);
        CompletableFuture<TcpSocketConnection> serverSide = new CompletableFuture<>();
        server.onConnection(serverSide::complete);
        assertTrue(server.start());
        int port = server.waitForPort();

        TcpSocketConnection client = new TcpSocketClient("localhost", port).connect();
        client.send(new byte[]{1, 2, 3}).join();
        TcpSocketConnection connection = serverSide.orTimeout(5, TimeUnit.SECONDS).join();
        // Wait until the bytes were read from the socket, before a receiver exists
        waitUntil(() -> connection.getReceivedBytes() == 3, "bytes read by server");

        ByteArrayOutputStream received = new ByteArrayOutputStream();
        connection.setReceiver(bytes -> {
            synchronized (received) {
                received.writeBytes(bytes);
            }
        }).join();
        client.send(new byte[]{4}).join();
        waitUntil(() -> {
            synchronized (received) {
                return received.size() == 4;
            }
        }, "all bytes delivered");
        assertArrayEquals(new byte[]{1, 2, 3, 4}, received.toByteArray());

        client.close();
        connection.close();
        server.stop();
    }

    @Test
    void tcpCloseIsIdempotentAndNotifiesOnce() throws Exception {
        TcpSocketServer server = new TcpSocketServer(0);
        CompletableFuture<TcpSocketConnection> serverSide = new CompletableFuture<>();
        server.onConnection(serverSide::complete);
        server.start();
        TcpSocketConnection client = new TcpSocketClient("localhost", server.waitForPort()).connect();

        AtomicInteger closed = new AtomicInteger();
        client.onClose(closed::incrementAndGet);
        List<Thread> threads = new CopyOnWriteArrayList<>();
        for (int i = 0; i < 8; i++) {
            threads.add(Thread.startVirtualThread(client::close));
        }
        for (Thread thread : threads) {
            thread.join();
        }
        assertEquals(1, closed.get());
        assertFalse(client.isOpen());

        // Callbacks registered after closing are called immediately
        AtomicInteger late = new AtomicInteger();
        client.onClose(late::incrementAndGet);
        assertEquals(1, late.get());

        // Sending on a closed connection fails
        CompletableFuture<Void> send = client.send(new byte[]{1});
        assertThrows(CompletionException.class, send::join);

        serverSide.orTimeout(5, TimeUnit.SECONDS).join().close();
        server.stop();
    }

    @Test
    void tcpServerStopAndRestart() throws Exception {
        TcpSocketServer server = new TcpSocketServer(0);
        assertTrue(server.start());
        assertFalse(server.start()); // Already running
        int port = server.waitForPort();
        assertTrue(port > 0);
        assertTrue(server.stop());
        assertFalse(server.isRunning());
        assertTrue(server.stop()); // Already stopped
        assertThrows(IOException.class, () -> new TcpSocketClient("localhost", port).connect().close());
    }

    @Test
    void tcpStartAndWaitForConnectionsHandlesEachConnectionOnce() throws Exception {
        TcpSocketServer server = new TcpSocketServer(0);
        List<TcpSocketConnection> connections = new CopyOnWriteArrayList<>();
        server.onConnection(connections::add);
        Thread serverThread = Thread.startVirtualThread(server::startAndWaitForConnections);
        int port = server.waitForPort();
        assertTrue(port > 0);
        TcpSocketConnection a = new TcpSocketClient("localhost", port).connect();
        TcpSocketConnection b = new TcpSocketClient("localhost", port).connect();
        waitUntil(() -> connections.size() == 2, "two connections");
        server.stop();
        serverThread.join(5000);
        assertFalse(serverThread.isAlive());
        assertEquals(2, connections.size());
        a.close();
        b.close();
        connections.forEach(TcpSocketConnection::close);
    }

    // MARK: UDP

    private static int freePort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void udpListenerMayConnectToOtherHosts() throws Exception {
        int portA = freePort();
        int portB = freePort();
        int portC = freePort();
        try (UdpSocket a = new UdpSocket(portA); UdpSocket b = new UdpSocket(portB)) {
            List<UdpConnection> connections = new CopyOnWriteArrayList<>();
            List<byte[]> frames = new CopyOnWriteArrayList<>();
            a.onConnection(connection -> {
                connections.add(connection);
                // Connecting to another host from within the listener must be possible
                a.connect("localhost", portC);
                connection.setReceiver(frame -> {
                    frames.add(frame);
                    return CompletableFuture.completedFuture(null);
                });
            });
            UdpConnection toA = b.connect("localhost", portA);
            toA.send(new byte[]{1}).join();
            waitUntil(() -> frames.size() == 1, "first frame");
            toA.send(new byte[]{2}).join();
            waitUntil(() -> frames.size() == 2, "second frame");
            assertEquals(1, connections.size());
        }
    }

    @Test
    void udpClosedConnectionIsReplacedByNewConnection() throws Exception {
        int portA = freePort();
        int portB = freePort();
        try (UdpSocket a = new UdpSocket(portA); UdpSocket b = new UdpSocket(portB)) {
            List<UdpConnection> connections = new CopyOnWriteArrayList<>();
            a.onConnection(connections::add);
            UdpConnection toA = b.connect("localhost", portA);
            toA.send(new byte[]{1}).join();
            waitUntil(() -> connections.size() == 1, "first connection");

            connections.getFirst().close();
            assertFalse(connections.getFirst().isOpen());
            toA.send(new byte[]{2}).join();
            waitUntil(() -> connections.size() == 2, "second connection");
            assertNotSame(connections.get(0), connections.get(1));
            assertTrue(connections.get(1).isOpen());

            // Connecting again after closing creates a new connection
            toA.close();
            UdpConnection again = b.connect("localhost", portA);
            assertNotSame(toA, again);
            assertTrue(again.isOpen());
        }
    }

    @Test
    void udpSendOnClosedConnectionFails() throws Exception {
        int portA = freePort();
        UdpConnection connection;
        try (UdpSocket a = new UdpSocket(portA)) {
            connection = a.connect("localhost", freePort());
        }
        assertFalse(connection.isOpen());
        assertThrows(CompletionException.class, () -> connection.send(new byte[]{1}).join());
    }

    @Test
    void udpOversizedDatagramsAreDropped() throws Exception {
        int portA = freePort();
        int portB = freePort();
        try (UdpSocket a = new UdpSocket(portA, 4); UdpSocket b = new UdpSocket(portB)) {
            List<byte[]> frames = new CopyOnWriteArrayList<>();
            a.onConnection(connection -> connection.setReceiver(frame -> {
                frames.add(frame);
                return CompletableFuture.completedFuture(null);
            }));
            UdpConnection toA = b.connect("localhost", portA);
            toA.send(new byte[]{1, 2, 3, 4, 5}).join();
            toA.send(new byte[]{1, 2, 3, 4}).join();
            waitUntil(() -> !frames.isEmpty(), "frame");
            Thread.sleep(100);
            assertEquals(1, frames.size());
            assertEquals(4, frames.getFirst().length);
        }
    }
}
