package soil.interfaces.tcp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.log.Logger;
import soil.log.NoLogger;
import soil.stream.StreamConnection;
import soil.stream.StreamReceiver;
import soil.utils.Actor;

/**
 * A connection over a TCP socket
 */
public class TcpSocketConnection extends Actor implements StreamConnection {

    /** A unique identifier to identify the connection */
    private final long uniqueId;

    /** The wrapped TCP socket connection */
    private final Socket socket;

    /** The receiver of incoming bytes */
    private volatile StreamReceiver receiver;

    /** Internal state to cancel the reading thread */
    private final AtomicBoolean running = new AtomicBoolean(true);

    /** Counter to track the number of received bytes */
    private final AtomicLong receivedByteCount = new AtomicLong(0);

    /** Counter to track the number of transmitted bytes */
    private final AtomicLong transmittedByteCount = new AtomicLong(0);

    /** The callback to execute when the connection is closed */
    private @Nullable Runnable _onClose;

    /** The logger to use for internal errors */
    private @NotNull Logger log;

    /** Keep track if the connection close was already handled */
    private volatile boolean closed = false;

    /**
     * Encapsulate a socket in a connection.
     * @param socket The socket to wrap.
     */
    TcpSocketConnection(Socket socket) {
        this(socket, null);
    }

    /**
     * Encapsulate a socket in a connection.
     * @param socket The socket to wrap.
     * @param logger The logger to use for internal errors
     */
    TcpSocketConnection(Socket socket, @Nullable Logger logger) {
        this.uniqueId = ThreadLocalRandom.current().nextLong();
        // Use a fake logger if none is provided
        if (logger == null) {
            this.log = NoLogger.get();
        } else {
            this.log = logger;
        }
        this.socket = socket;
        startReading();
    }

    /**
     * The unique identifier of this connection.
     * @return A random integer assigned during object creation.
     */
    public long getUniqueId() {
        return uniqueId;
    }

    /**
     * Set the logger for internal errors (read, write, or close)
     * @param logger The logger to use
     */
    public void setLogger(@NotNull Logger logger) {
        log = logger;
    }

    /**
     * Send bytes to the component via the underlying transport layer.
     *
     * @param bytes The bytes to send
     * @return A CompletableFuture representing the transmission request.
     *         Note: Does not guarantee delivery, only that the bytes handled.
     */
    @Override
    public @NotNull CompletableFuture<Void> send(byte @NotNull [] bytes) {
        if (!isOpen()) {
            log.error("Connection not open, can't send " + bytes.length + " bytes");
            return CompletableFuture.completedFuture(null);
        }
        return run(() -> {
            try {
                OutputStream out = socket.getOutputStream();
                synchronized(out) {
                    out.write(bytes);
                    out.flush();
                }
                transmittedByteCount.addAndGet(bytes.length);
            } catch (IOException e) {
                log.error("Failed to send data over socket: " + e);
            }
        });
    }

    /**
     * Set the receiver for encoded data from this connection.
     *
     * @param receiver The receiver of the data coming in over this connection
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(StreamReceiver receiver) {
        return run(() -> { this.receiver = receiver; });
    }

    /**
     * Get the current receiver of stream bytes.
     * @return The current receiver
     */
    @Override
    public @NotNull CompletableFuture<@Nullable StreamReceiver> getReceiver() {
        return run(() -> receiver);
    }

    private void startReading() {
        Thread.startVirtualThread(() -> {
            try (InputStream in = socket.getInputStream()) {
                byte[] buffer = new byte[1024];
                int read;
                while (running.get() && (read = in.read(buffer)) != -1) {
                    if (receiver == null) {
                        continue;
                    }
                    byte[] actual = new byte[read];
                    System.arraycopy(buffer, 0, actual, 0, read);
                    receivedByteCount.addAndGet(read);
                    receiver.accept(actual);
                }
            } catch (IOException e) {
                log.error("Failed to read from socket: " + e);
            } finally {
                close();
            }
        });
    }

    /**
     * Get the total number of bytes received over the connection
     * @return The total number of received bytes
     */
    public long getReceivedBytes() {
        return receivedByteCount.get();
    }

    /**
     * Get the total number of bytes transmitted over the connection
     * @return The total number of transmitted bytes
     */
    public long getTransmittedBytes() {
        return transmittedByteCount.get();
    }

    /**
     * Reset the byte counts for this connection
     */
    public void resetCounters() {
        receivedByteCount.set(0);
        transmittedByteCount.set(0);
    }

    // MARK: Connection

    /**
     * Indicate if the socket is connected and listening for data.
     * @return `true`, if the socket is connected and listening.
     */
    @Override
    public boolean isOpen() {
        return !closed && !socket.isClosed() && socket.isConnected();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        _onClose = callback;
    }

    /**
     * Close the socket, if it is not closed already.
     * <br>
     * The callback provided to onClose() is run after the connection is closed.
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        running.set(false);
        if (!socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException e) {
                log.warn("Failed to close socket: " + e);
            }
        }
        if (_onClose != null) {
            this._onClose.run();
            _onClose = null;
        }
        shutdown();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o instanceof TcpSocketConnection other) {
            return other.uniqueId == uniqueId;
        }
        return false;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(uniqueId);
    }
}