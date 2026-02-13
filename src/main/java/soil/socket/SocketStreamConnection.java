package soil.socket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import soil.stream.StreamConnection;
import soil.stream.StreamReceiver;

public class SocketStreamConnection implements StreamConnection {

    private final Socket socket;
    private volatile StreamReceiver receiver;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicLong receivedByteCount = new AtomicLong(0);
    private final AtomicLong transmittedByteCount = new AtomicLong(0);

    SocketStreamConnection(Socket socket) {
        this.socket = socket;
        startReading();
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
        if (!running.get()) {
            System.out.println("TCP Client: Connection not open, can't send " + bytes.length + " bytes");
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            try {
                OutputStream out = socket.getOutputStream();
                out.write(bytes);
                out.flush();
                transmittedByteCount.addAndGet(bytes.length);
            } catch (IOException e) {
                System.out.println("Failed to send data over socket: " + e);
                throw new RuntimeException(e);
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
                System.out.println("Failed to read from socket: " + e);
            }
            finally { shutdown(); }
        });
    }

    /** Gracefully close this connection */
    public void shutdown() {
        if (!running.get()) {
            return;
        }
        running.set(false);
        try {
            socket.close();
        } catch (IOException e) {
            System.out.println("Failed to close socket: " + e);
        }
    }

    /**
     * Indicate if the socket is connected and listening for data.
     * @return `true`, if the socket is connected and listening.
     */
    public boolean isRunning() {
        return running.get();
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
}