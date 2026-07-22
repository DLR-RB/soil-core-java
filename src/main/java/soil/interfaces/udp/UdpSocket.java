package soil.interfaces.udp;

import org.jetbrains.annotations.Nullable;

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
        return connections.computeIfAbsent(remote, address -> new UdpConnection(socket, address));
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
        byte[] buffer = new byte[maximumPayloadLength];
        while (!socket.isClosed()) {

            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

            try {
                socket.receive(packet);

                InetSocketAddress remote = new InetSocketAddress(packet.getAddress(), packet.getPort());

                UdpConnection connection = connections.computeIfAbsent(remote, address -> {
                    UdpConnection conn = new UdpConnection(socket, address);

                    Consumer<UdpConnection> listener = connectionListener;
                    if (listener != null) {
                        listener.accept(conn);
                    }
                    return conn;
                });

                byte[] frame = Arrays.copyOf(packet.getData(), packet.getLength());
                connection.deliver(frame);
            } catch (IOException e) {
                // TODO: Handle/log some errors, close after repeated failures
                break;
            }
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
