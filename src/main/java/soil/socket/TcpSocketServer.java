package soil.socket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.Nullable;

import soil.stream.StreamConnection;
import soil.stream.StreamReceiver;

/** TCP server exposing each connection as a StreamConnection */
public class TcpSocketServer {

    private final int requestedPort;
    private @Nullable ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final CopyOnWriteArrayList<Socket> clientSockets = new CopyOnWriteArrayList<>();

    public TcpSocketServer(int port) {
        this.requestedPort = port;
    }

    /** Returns the actual port the server is listening on */
    public int getLocalPort() {
        if (serverSocket == null) {
            throw new IllegalStateException("Server not started yet");
        }
        return serverSocket.getLocalPort();
    }

    /** Indicatre if the server is running */
    public boolean isRunning() {
        return running.get();
    }

    /** Start the server and handle connections via the provided handler */
    public void start(ConnectionHandler handler) throws IOException {
        if (running.get()) {
            return;
        }
        serverSocket = new ServerSocket(requestedPort);
        running.set(true);

        while (running.get()) {
            try {
                Socket socket = serverSocket.accept();
                clientSockets.add(socket);

                Thread.startVirtualThread(() -> {
                    StreamConnection connection = new SocketStreamConnection(socket);
                    handler.onConnection(connection);
                });
            } catch (IOException e) {
                if (running.get()) {
                    e.printStackTrace();
                }
            }
        }
    }

    /** Gracefully stops the server and closes all client connections */
    public void stop() throws IOException {
        running.set(false);
        if (serverSocket != null) {
            serverSocket.close();
        }
        for (Socket s : clientSockets) {
            try {
                s.close();
            } catch (IOException ignored) {

            }
        }
        clientSockets.clear();
    }

    /** Callback for new connections */
    public interface ConnectionHandler {
        void onConnection(StreamConnection connection);
    }

    /** StreamConnection implementation backed by a Socket */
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
            running.set(false);
            try { socket.close(); } catch (IOException ignored) {}
        }
    }
}
