package soil.socket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import soil.stream.StreamConnection;
import soil.stream.StreamReceiver;

/** TCP client exposing a connected StreamConnection */
public class TcpSocketClient {

    private final String host;
    private final int port;

    public TcpSocketClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /** Connect to server and return a StreamConnection */
    public SocketStreamConnection connect() throws IOException {
        Socket socket = new Socket(host, port);
        return new SocketStreamConnection(socket);
    }

    public static class SocketStreamConnection implements StreamConnection {

        private final Socket socket;
        private volatile StreamReceiver receiver;
        private final AtomicBoolean running = new AtomicBoolean(true);

        public SocketStreamConnection(Socket socket) {
            this.socket = socket;
            startReading();
        }

        @Override
        public CompletableFuture<Void> send(byte[] bytes) {
            if (!running.get()) {
                return CompletableFuture.completedFuture(null);
            }
            return CompletableFuture.runAsync(() -> {
                try {
                    OutputStream out = socket.getOutputStream();
                    out.write(bytes);
                    out.flush();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }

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
                        StreamReceiver r = receiver;
                        if (r != null) {
                            byte[] actual = new byte[read];
                            System.arraycopy(buffer, 0, actual, 0, read);
                            r.didReceive(actual);
                        }
                    }
                } catch (IOException ignored) {}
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
            } catch (IOException ignored) {

            }
        }
    }
}
