package soil.interfaces.udp;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import soil.framing.FrameConnection;
import soil.framing.FrameReceiver;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A connection to a remote via UDP.
 * <br>
 * UDP does not really have connections, but this class represents a data exchange with a remote endpoint.
 * There is no support for multiple parallel connections to a single remote address.
 */
public final class UdpConnection implements FrameConnection {

    /** The shared datagram socket, provided by a UdpSocket instance */
    final DatagramSocket socket;

    /** The address of the remote */
    final InetSocketAddress remote;

    /** The receiver of frames coming in over this connection */
    private final AtomicReference<FrameReceiver> receiver = new AtomicReference<>();

    /** The callback to execute when the connection is closed */
    private final AtomicReference<Runnable> closeCallback = new AtomicReference<>();

    /**
     * Indicate if the connection was closed (manually,
     * or by the UDP socket class that created the connection.
     * <br>
     * We don't just check for socket.isClosed(), because other connections can remain open
     * even if one connection has been closed manually.
     */
    private volatile boolean open = true;

    /**
     * Create a UDP connection.
     * This function is called by UdpSocket instances
     * @param socket The shared datagram socket
     * @param remote The address of the remote
     */
    UdpConnection(DatagramSocket socket, InetSocketAddress remote) {
        this.socket = socket;
        this.remote = remote;
    }

    // MARK: UDP data flow

    /**
     * Internal function called by the UdpSocket instance that created the connection,
     * when a new frame is received for the connection
     * @param frame The received frame
     * @return A future to wait until the frame was accepted
     */
    @NotNull CompletableFuture<Void> deliver(byte[] frame) {
        FrameReceiver frameReceiver = receiver.get();

        if (frameReceiver == null) {
            return CompletableFuture.completedFuture(null);
        }
        return frameReceiver.accept(frame);
    }

    // MARK: FrameConnection

    @Override
    public @NotNull CompletableFuture<Void> send(byte @NotNull [] message) {
        if (!open) {
            return CompletableFuture.completedFuture(null);
        }

        try {
            DatagramPacket packet = new DatagramPacket(message, message.length, remote);
            socket.send(packet);
            return CompletableFuture.completedFuture(null);

        } catch (IOException e) {
            if (socket.isClosed()) {
                close();
            }
            return CompletableFuture.completedFuture(null);
        }
    }

    // MARK: FrameDistributor

    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable  FrameReceiver receiver) {
        this.receiver.set(receiver);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<FrameReceiver> getReceiver() {
        return CompletableFuture.completedFuture(receiver.get());
    }

    // MARK: Connection

    @Override
    public boolean isOpen() {
        return open && !socket.isClosed();
    }

    @Override
    public void onClose(Runnable callback) {
        closeCallback.set(callback);
    }

    @Override
    public void close() {
        if (!open) {
            return;
        }
        open = false;

        Runnable callback = closeCallback.get();
        if (callback != null) {
            callback.run();
        }
        // TODO: Notify UdpSocket that this connection is closed?
    }
}
