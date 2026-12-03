package de.dlr.soil.interfaces;

import org.junit.jupiter.api.Test;

import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.interfaces.tcp.TcpSocketClient;
import de.dlr.soil.interfaces.tcp.TcpSocketConnection;
import de.dlr.soil.interfaces.tcp.TcpSocketServer;
import de.dlr.soil.interfaces.udp.UdpConnection;
import de.dlr.soil.interfaces.udp.UdpSocket;
import de.dlr.soil.messaging.MessageConnection;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests that connections are closed properly, and that close callbacks run
 * when either the local side or the remote side closes the connection.
 */
class CloseCallbackTests {

    private static void waitUntil(BooleanSupplier condition, String description) {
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

    private static int freePort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(0)) {
            return socket.getLocalPort();
        }
    }

    /** A connected pair of TCP connections */
    private record TcpPair(TcpSocketServer server, TcpSocketConnection client, TcpSocketConnection accepted) {
        void cleanUp() {
            client.close();
            accepted.close();
            server.stop();
        }
    }

    private static TcpPair connectTcp() throws IOException {
        TcpSocketServer server = new TcpSocketServer(0);
        CompletableFuture<TcpSocketConnection> accepted = new CompletableFuture<>();
        server.onConnection(accepted::complete);
        assertTrue(server.start());
        TcpSocketConnection client = new TcpSocketClient("localhost", server.waitForPort()).connect();
        return new TcpPair(server, client, accepted.orTimeout(5, TimeUnit.SECONDS).join());
    }

    // MARK: TCP

    @Test
    void tcpRemoteCloseRunsCallbackOnce() throws Exception {
        TcpPair pair = connectTcp();
        AtomicInteger serverClosed = new AtomicInteger();
        AtomicInteger clientClosed = new AtomicInteger();
        pair.accepted.onClose(serverClosed::incrementAndGet);
        pair.client.onClose(clientClosed::incrementAndGet);

        pair.client.close();
        assertEquals(1, clientClosed.get());
        assertFalse(pair.client.isOpen());

        waitUntil(() -> serverClosed.get() > 0, "server side notified of remote close");
        assertFalse(pair.accepted.isOpen());

        // Closing again must not repeat the callbacks
        pair.accepted.close();
        pair.client.close();
        Thread.sleep(50);
        assertEquals(1, serverClosed.get());
        assertEquals(1, clientClosed.get());
        assertThrows(CompletionException.class, () -> pair.accepted.send(new byte[]{1}).join());
        pair.server.stop();
    }

    @Test
    void tcpRemoteCloseIsDetectedInBothDirections() throws Exception {
        TcpPair pair = connectTcp();
        AtomicInteger clientClosed = new AtomicInteger();
        pair.client.onClose(clientClosed::incrementAndGet);

        pair.accepted.close();
        waitUntil(() -> clientClosed.get() > 0, "client notified of remote close");
        assertFalse(pair.client.isOpen());
        assertEquals(1, clientClosed.get());
        pair.cleanUp();
    }

    @Test
    void tcpRemoteCloseIsPropagatedThroughLayers() throws Exception {
        TcpPair pair = connectTcp();
        MessageConnection local = pair.client
                .apply(new SyncByteLengthFraming())
                .apply(new JsonEncoding());
        AtomicInteger closed = new AtomicInteger();
        local.onClose(closed::incrementAndGet);
        assertTrue(local.isOpen());

        pair.accepted.close();

        waitUntil(() -> closed.get() > 0, "layered connection notified of remote close");
        assertFalse(local.isOpen());
        assertEquals(1, closed.get());
        pair.cleanUp();
    }

    @Test
    void tcpCallbackReplacementOnlyRunsLatestCallback() throws Exception {
        TcpPair pair = connectTcp();
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        pair.client.onClose(first::incrementAndGet);
        pair.client.onClose(second::incrementAndGet);
        pair.client.close();
        assertEquals(0, first.get());
        assertEquals(1, second.get());
        pair.cleanUp();
    }

    @Test
    void tcpCloseCallbackRegisteredConcurrentlyRunsExactlyOnce() throws Exception {
        for (int i = 0; i < 200; i++) {
            TcpPair pair = connectTcp();
            AtomicInteger count = new AtomicInteger();
            Runnable callback = count::incrementAndGet;
            Thread closer = Thread.startVirtualThread(pair.client::close);
            pair.client.onClose(callback);
            closer.join();
            assertEquals(1, count.get(), "Callback must run exactly once in iteration " + i);
            pair.cleanUp();
        }
    }

    // MARK: UDP

    @Test
    void udpCloseRunsCallbackOnce() throws Exception {
        int portA = freePort();
        int portB = freePort();
        try (UdpSocket a = new UdpSocket(portA)) {
            UdpConnection connection = a.connect("localhost", portB);
            AtomicInteger closed = new AtomicInteger();
            connection.onClose(closed::incrementAndGet);
            assertTrue(connection.isOpen());

            connection.close();
            connection.close();
            assertEquals(1, closed.get());
            assertFalse(connection.isOpen());
            assertThrows(CompletionException.class, () -> connection.send(new byte[]{1}).join());
        }
    }

    @Test
    void udpCallbackRegisteredAfterCloseRunsImmediately() throws Exception {
        int portA = freePort();
        try (UdpSocket a = new UdpSocket(portA)) {
            UdpConnection connection = a.connect("localhost", freePort());
            connection.close();

            AtomicInteger late = new AtomicInteger();
            connection.onClose(late::incrementAndGet);
            assertEquals(1, late.get());
        }
    }

    @Test
    void udpClosingSocketClosesAllConnectionsAndRunsCallbacks() throws Exception {
        int portA = freePort();
        int portB = freePort();
        UdpSocket a = new UdpSocket(portA);
        UdpSocket b = new UdpSocket(portB);
        try {
            List<UdpConnection> incoming = new CopyOnWriteArrayList<>();
            b.onConnection(incoming::add);

            UdpConnection toB = a.connect("localhost", portB);
            UdpConnection toOther = a.connect("localhost", freePort());
            toB.send(new byte[]{1}).join();
            waitUntil(() -> incoming.size() == 1, "incoming connection");

            AtomicInteger closed = new AtomicInteger();
            toB.onClose(closed::incrementAndGet);
            toOther.onClose(closed::incrementAndGet);
            incoming.getFirst().onClose(closed::incrementAndGet);

            a.close();
            assertEquals(2, closed.get());
            assertFalse(toB.isOpen());
            assertFalse(toOther.isOpen());

            b.close();
            assertEquals(3, closed.get());
            assertFalse(incoming.getFirst().isOpen());

            // Closing the socket twice doesn't repeat callbacks
            a.close();
            b.close();
            assertEquals(3, closed.get());
        } finally {
            a.close();
            b.close();
        }
    }

    @Test
    void udpClosedConnectionIsRemovedFromSocket() throws Exception {
        int portA = freePort();
        try (UdpSocket a = new UdpSocket(portA)) {
            InetSocketAddress remote = new InetSocketAddress("localhost", freePort());
            UdpConnection first = a.connect(remote);
            UdpConnection sameRemote = a.connect(remote);
            assertSame(first, sameRemote);
            first.close();
            UdpConnection second = a.connect(remote);
            assertNotSame(first, second);
            assertTrue(second.isOpen());
        }
    }
}
