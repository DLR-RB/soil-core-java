package de.dlr.soil.interfaces.tcp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.log.Logger;
import de.dlr.soil.log.NoLogger;
import de.dlr.soil.stream.StreamConnection;
import de.dlr.soil.stream.StreamReceiver;
import de.dlr.soil.utils.Actor;

/**
 * A connection over a TCP socket
 */
public class TcpSocketConnection extends Actor implements StreamConnection {

    /** A unique identifier to identify the connection */
    private final long uniqueId;

    /** The wrapped TCP socket connection */
    private final Socket socket;

    /** The receiver of incoming bytes, guarded by receiveLock */
    private @Nullable StreamReceiver receiver;

    /** Lock for the receiver and the bytes received before a receiver was set */
    private final Object receiveLock = new Object();

    /** Bytes received before a receiver was set, delivered once a receiver is available */
    private final List<byte[]> pendingBytes = new ArrayList<>();

    /** The number of bytes in pendingBytes */
    private int pendingByteCount = 0;

    /** The maximum number of bytes to buffer while no receiver is set */
    private static final int MAX_PENDING_BYTES = 1 << 20;

    /** Internal state to cancel the reading thread */
    private final AtomicBoolean running = new AtomicBoolean(true);

    /** Counter to track the number of received bytes */
    private final AtomicLong receivedByteCount = new AtomicLong(0);

    /** Counter to track the number of transmitted bytes */
    private final AtomicLong transmittedByteCount = new AtomicLong(0);

    /** The callback to execute when the connection is closed */
    private final AtomicReference<Runnable> onCloseCallback = new AtomicReference<>();

    /** The logger to use for internal errors */
    private volatile @NotNull Logger log;

    /** Keep track if the connection close was already handled */
    private final AtomicBoolean closed = new AtomicBoolean(false);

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
            return CompletableFuture.failedFuture(new IOException("Connection is closed"));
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
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    /**
     * Set the receiver of incoming bytes.
     * <br>
     * Bytes received before a receiver is set are buffered (up to 1 MB),
     * and delivered to the first receiver.
     * @param receiver The receiver of the bytes
     * @return A completed future, the receiver is set immediately
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable StreamReceiver receiver) {
        synchronized (receiveLock) {
            this.receiver = receiver;
            if (receiver != null) {
                for (byte[] bytes : pendingBytes) {
                    receiver.accept(bytes);
                }
                pendingBytes.clear();
                pendingByteCount = 0;
            }
        }
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Get the current receiver of stream bytes.
     * @return The current receiver
     */
    @Override
    public @NotNull CompletableFuture<@Nullable StreamReceiver> getReceiver() {
        synchronized (receiveLock) {
            return CompletableFuture.completedFuture(receiver);
        }
    }

    private void startReading() {
        Thread.startVirtualThread(() -> {
            try (InputStream in = socket.getInputStream()) {
                byte[] buffer = new byte[1024];
                int read;
                while (running.get() && (read = in.read(buffer)) != -1) {
                    byte[] actual = new byte[read];
                    System.arraycopy(buffer, 0, actual, 0, read);
                    receivedByteCount.addAndGet(read);
                    deliver(actual);
                }
            } catch (IOException e) {
                log.error("Failed to read from socket: " + e);
            } finally {
                close();
            }
        });
    }

    /**
     * Deliver received bytes to the receiver, or buffer them until a receiver is set
     * @param bytes The received bytes
     */
    private void deliver(byte[] bytes) {
        synchronized (receiveLock) {
            StreamReceiver r = receiver;
            if (r != null) {
                r.accept(bytes);
                return;
            }
            if (pendingByteCount + bytes.length > MAX_PENDING_BYTES) {
                log.warn("No receiver set, discarding " + bytes.length + " received bytes");
                return;
            }
            pendingBytes.add(bytes);
            pendingByteCount += bytes.length;
        }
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
        return !closed.get() && !socket.isClosed() && socket.isConnected();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        onCloseCallback.set(callback);
        if (callback != null && closed.get()) {
            // Already closed, so notify immediately (only once)
            Runnable pending = onCloseCallback.getAndSet(null);
            if (pending != null) {
                pending.run();
            }
        }
    }

    /**
     * Close the socket, if it is not closed already.
     * <br>
     * The callback provided to onClose() is run after the connection is closed.
     */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        running.set(false);
        if (!socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException e) {
                log.warn("Failed to close socket: " + e);
            }
        }
        Runnable callback = onCloseCallback.getAndSet(null);
        if (callback != null) {
            callback.run();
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