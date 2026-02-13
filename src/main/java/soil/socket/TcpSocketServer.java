package soil.socket;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.Nullable;

/** TCP server exposing each connection as a StreamConnection */
public class TcpSocketServer {

    private final int requestedPort;
    private @Nullable ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);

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

    /**
     * Wait for the local port until the socket is bound.
     * @return The local port, or -1 if the server did not start.
     */
    public int waitForPort() {
        int tries = 10;
        while (tries > 0) {
            if (serverSocket != null) {
                int port = serverSocket.getLocalPort();
                if (port >= 0) {
                    return port;
                }
            }
            try { Thread.sleep(50); }
            catch (InterruptedException e) { }
            tries -= 1;
        }
        return -1;
    }

    /** Indicatre if the server is running */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Start the server on a virtual thread and handle connections via the provided handler.
     * @param handler The handler to call for new client connections
     */
    public boolean start(ConnectionHandler handler) {
        if (!start()) {
            return false;
        }
        Thread.startVirtualThread(() -> {
            waitForConnections(handler);
        });
        return true;
    }

    /**
     * Start the server on a virtual thread and handle connections via the provided handler.
     * @param handler The handler to call for new client connections
     */
    private boolean start() {
        if (isRunning()) {
            return true;
        }
        try {
            serverSocket = new ServerSocket(requestedPort);
        } catch (IOException e) {
            System.out.println("Failed to start server: " + e);
            return false;
        }
        running.set(true);
        return true;
    }

    /**
     * Start the server and continuously handle new connections via the provided handler.
     *
     * @param handler The handler to call for new client connections
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    public void startAndWaitForConnections(ConnectionHandler handler) {
        if (!start()) {
            return;
        }
        waitForConnections(handler);
    }

    /**
     * Continuously handle new connections via the provided handler.
     *
     * @param handler The handler to call for new client connections
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    private void waitForConnections(ConnectionHandler handler) {
        while (isRunning()) {
            try {
                Socket socket = serverSocket.accept();
                SocketStreamConnection connection = new SocketStreamConnection(socket);
                handler.onConnection(connection);
            } catch (IOException e) {
                if (isRunning()) {
                    e.printStackTrace();
                }
            }
        }
    }

    /** Gracefully stops the server and closes all client connections */
    public void stop() throws IOException {
        if (!isRunning()) {
            return;
        }
        running.set(false);
        if (serverSocket != null) {
            serverSocket.close();
        }
    }

    /** Callback for new connections */
    public interface ConnectionHandler {
        void onConnection(SocketStreamConnection connection);
    }
}
