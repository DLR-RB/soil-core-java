package de.dlr.soil.interfaces.udp;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.FrameReceiver;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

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
    private final AtomicBoolean open = new AtomicBoolean(true);

    /** Notifies the socket when the connection is closed */
    private final @Nullable Consumer<UdpConnection> onRemove;

    /**
     * Create a UDP connection.
     * This function is called by UdpSocket instances
     * @param socket The shared datagram socket
     * @param remote The address of the remote
     * @param onRemove Called when the connection is closed, to remove it from the socket
     */
    UdpConnection(DatagramSocket socket, InetSocketAddress remote, @Nullable Consumer<UdpConnection> onRemove) {
        this.socket = socket;
        this.remote = remote;
        this.onRemove = onRemove;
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
        if (!isOpen()) {
            return CompletableFuture.failedFuture(new IOException("UDP connection is closed"));
        }

        try {
            DatagramPacket packet = new DatagramPacket(message, message.length, remote);
            socket.send(packet);
            return CompletableFuture.completedFuture(null);

        } catch (IOException e) {
            if (socket.isClosed()) {
                close();
            }
            return CompletableFuture.failedFuture(e);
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
        return open.get() && !socket.isClosed();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        closeCallback.set(callback);
        if (callback != null && !open.get()) {
            // Already closed, so notify immediately (only once)
            Runnable pending = closeCallback.getAndSet(null);
            if (pending != null) {
                pending.run();
            }
        }
    }

    /**
     * Close the connection.
     * <br>
     * The connection is removed from its socket, so that new data from the remote creates a new connection.
     * The shared socket itself remains open, and must be closed separately.
     */
    @Override
    public void close() {
        if (!open.compareAndSet(true, false)) {
            return;
        }
        if (onRemove != null) {
            onRemove.accept(this);
        }
        Runnable callback = closeCallback.getAndSet(null);
        if (callback != null) {
            callback.run();
        }
    }
}
