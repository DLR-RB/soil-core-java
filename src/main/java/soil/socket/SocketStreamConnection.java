package soil.socket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.log.Logger;
import soil.log.NoLogger;
import soil.storage.Actor;
import soil.stream.StreamConnection;
import soil.stream.StreamReceiver;

public class SocketStreamConnection extends Actor implements StreamConnection {

    private final Socket socket;
    private volatile StreamReceiver receiver;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicLong receivedByteCount = new AtomicLong(0);
    private final AtomicLong transmittedByteCount = new AtomicLong(0);

    private @Nullable Runnable onClose;
    private @Nullable Logger log;

    SocketStreamConnection(Socket socket) {
        this(socket, null);
    }

    SocketStreamConnection(Socket socket, @Nullable Logger log) {
        // Use a fake logger if none is provided
        if (log == null) {
            this.log = new NoLogger();
        } else {
            this.log = log;
        }
        this.socket = socket;
        startReading();
    }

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
    public CompletableFuture<Void> send(byte[] bytes) {
        if (!isOpen()) {
            log.error("Connection not open, can't send " + bytes.length + " bytes");
            return CompletableFuture.completedFuture(null);
        }
        return run(() -> {
            try {
                OutputStream out = socket.getOutputStream();
                out.write(bytes);
                out.flush();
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
    public void setReceiver(StreamReceiver receiver) {
        this.receiver = receiver;
    }

    private void startReading() {
        Thread.startVirtualThread(() -> {
            try (InputStream in = socket.getInputStream()) {
                byte[] buffer = new byte[1024];
                int read;
                while (running.get() && (read = in.read(buffer)) != -1) {
                    if (receiver != null) {
                        byte[] actual = new byte[read];
                        System.arraycopy(buffer, 0, actual, 0, read);
                        receivedByteCount.addAndGet(read);
                        receiver.didReceive(actual);
                    }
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

    // MARK: Connection

    /**
     * Indicate if the socket is connected and listening for data.
     * @return `true`, if the socket is connected and listening.
     */
    @Override
    public boolean isOpen() {
        return !socket.isClosed() && socket.isConnected();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        onClose = callback;
    }

    @Override
    public void close() {
        if (socket.isClosed()) {
            return;
        }
        try {
            socket.close();
        } catch (IOException e) {
            log.warn("Failed to close socket: " + e);
        }
        if (onClose != null) {
            onClose(onClose);
            onClose = null;
        }
    }
}