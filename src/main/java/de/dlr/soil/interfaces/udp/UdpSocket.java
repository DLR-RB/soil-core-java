package de.dlr.soil.interfaces.udp;

import org.jetbrains.annotations.Nullable;

import de.dlr.soil.log.Logger;
import de.dlr.soil.log.OptionalLogger;

import java.io.IOException;
import java.net.*;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * A class to establish SOIL connections via UDP.
 * <br>
 * UDP has no concept of client or server, so this class handles both cases.
 * New incoming connections can be handled via `onConnection()`,
 * while new outgoing connections can be started using `connect()`.
 * <br>
 * Note that UDP doesn't guarantee delivery or order of datagrams,
 * while SOIL assumes lossless delivery (see the transport layer requirements in Messages.md).
 * Datagrams larger than the maximum payload length are dropped.
 */
public class UdpSocket implements AutoCloseable {

    /** The shared socket for all connections */
    private final DatagramSocket socket;

    /** A map of all established connections */
    private final Map<InetSocketAddress, UdpConnection> connections = new ConcurrentHashMap<>();

    /** The consumer of new incoming connections */
    private volatile @Nullable Consumer<UdpConnection> connectionListener;

    /** The maximum size of UDP frames */
    private final int maximumPayloadLength;

    /** The logger for internal errors */
    private final OptionalLogger log = new OptionalLogger();

    /** The number of consecutive receive errors, after which the socket is closed */
    private static final int MAX_CONSECUTIVE_ERRORS = 10;

    /**
     * Create a UDP socket.
     * @param localPort The local port where remotes can connect, and from where outgoing connections are initiated
     * @throws SocketException If the socket could not be opened
     */
    public UdpSocket(int localPort) throws SocketException {
        this(localPort, 65535);
    }

    /**
     * Create a UDP socket.
     * @param localPort The local port where remotes can connect, and from where outgoing connections are initiated
     * @param maximumPayloadLength The maximum number of bytes in an incoming UDP frame
     * @throws SocketException If the socket could not be opened
     */
    public UdpSocket(int localPort, int maximumPayloadLength) throws SocketException {
        this.socket = new DatagramSocket(localPort);
        this.maximumPayloadLength = maximumPayloadLength;

        Thread.ofVirtual().start(this::receiveLoop);
    }

    // MARK: Connections

    /**
     * Create a connection to a remote
     * @param host The hostname of the remote
     * @param port The port of the remote
     * @return A connection to the specified remote
     */
    public UdpConnection connect(String host, int port) {
        return connect(new InetSocketAddress(host, port));
    }

    /**
     * Create a connection to a remote
     * @param address The address of the remote
     * @param port The port of the remote
     * @return A connection to the specified remote
     */
    public UdpConnection connect(InetAddress address, int port) {
        return connect(new InetSocketAddress(address, port));
    }

    /**
     * Create a connection to a remote
     * @param remote The address of the remote
     * @return A connection to the specified remote
     */
    public UdpConnection connect(InetSocketAddress remote) {
        return getOrCreateConnection(remote).connection;
    }

    /**
     * Set the logger for internal errors
     * @param logger The logger to use
     */
    public void setLogger(@Nullable Logger logger) {
        log.setLogger(logger);
    }

    private record CreatedConnection(UdpConnection connection, boolean isNew) { }

    private CreatedConnection getOrCreateConnection(InetSocketAddress remote) {
        UdpConnection existing = connections.get(remote);
        if (existing != null) {
            return new CreatedConnection(existing, false);
        }
        UdpConnection created = new UdpConnection(socket, remote, this::didClose);
        existing = connections.putIfAbsent(remote, created);
        if (existing != null) {
            return new CreatedConnection(existing, false);
        }
        return new CreatedConnection(created, true);
    }

    /**
     * Remove a closed connection, so that new data from the remote creates a new connection
     */
    private void didClose(UdpConnection connection) {
        connections.remove(connection.remote, connection);
    }

    /**
     * Register a consumer of incoming connections
     * @param consumer The new consumer of incoming connections
     */
    public void onConnection(@Nullable Consumer<UdpConnection> consumer) {
        this.connectionListener = consumer;
    }

    // MARK: Frame reception

    private void receiveLoop() {
        // One additional byte to detect datagrams that are too large
        byte[] buffer = new byte[maximumPayloadLength + 1];
        int consecutiveErrors = 0;
        while (!socket.isClosed()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(packet);
            } catch (IOException e) {
                if (socket.isClosed()) {
                    break;
                }
                consecutiveErrors++;
                log.error("Failed to receive UDP datagram: " + e);
                if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                    log.error("Closing UDP socket after " + consecutiveErrors + " consecutive errors");
                    break;
                }
                continue;
            }
            consecutiveErrors = 0;
            if (packet.getLength() > maximumPayloadLength) {
                log.warn("Dropping UDP datagram larger than " + maximumPayloadLength + " bytes");
                continue;
            }
            InetSocketAddress remote = new InetSocketAddress(packet.getAddress(), packet.getPort());
            CreatedConnection result = getOrCreateConnection(remote);
            if (result.isNew) {
                // Notify outside of the connection map update, so that the listener may use the socket
                Consumer<UdpConnection> listener = connectionListener;
                if (listener != null) {
                    listener.accept(result.connection);
                }
            }
            byte[] frame = Arrays.copyOf(packet.getData(), packet.getLength());
            result.connection.deliver(frame);
        }
        close();
    }

    // MARK: AutoCloseable

    @Override
    public void close() {
        if (!socket.isClosed()) {
            socket.close();
        }
        didClose();
    }

    /**
     * Close all connections of the client
     */
    private void didClose() {
        for (UdpConnection connection : connections.values()) {
            connection.close();
        }
        connections.clear();
        connectionListener = null;
    }
}
