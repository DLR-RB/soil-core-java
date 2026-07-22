package soil.interfaces.tcp;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import soil.log.Logger;

/**
 * TCP server exposing each connection as a StreamConnection
 */
public class TcpSocketServer {

    private final int requestedPort;
    private @Nullable ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** The consumer of new incoming connections */
    private volatile @Nullable Consumer<TcpSocketConnection> connectionListener;

    /// The logger assigned to each new connection
    private final @Nullable Logger defaultConnectionLogger;

    /**
     * Create a TCP server for connection
     * @param port The local port to use for the server
     */
    public TcpSocketServer(int port) {
        this(port, null);
    }

    /**
     * Create a TCP server for connection
     * @param port The local port to use for the server
     * @param defaultConnectionLogger The logger to use for incoming connections
     */
    public TcpSocketServer(int port, @Nullable Logger defaultConnectionLogger) {
        this.requestedPort = port;
        this.defaultConnectionLogger = defaultConnectionLogger;
    }

    /**
     * Returns the actual port the server is listening on
     * @return the local port
     */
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
            catch (InterruptedException e) {
                // Wait
            }
            tries -= 1;
        }
        return -1;
    }

    /**
     * Indicate if the server is running
     * @return true, if the server is running
     */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Register a consumer of incoming connections
     * @param consumer The new consumer of incoming connections
     */
    public void onConnection(@Nullable Consumer<TcpSocketConnection> consumer) {
        this.connectionListener = consumer;
    }


    /**
     * Start the server on a virtual thread
     * @return true, if the server was started or is started
     */
    public boolean start() {
        if (isRunning()) {
            return false;
        }
        try {
            serverSocket = new ServerSocket(requestedPort);
        } catch (IOException e) {
            //throw new RuntimeException(e);
            return false;
        }
        running.set(true);

        Thread.startVirtualThread(this::waitForConnections);
        return true;
    }

    /**
     * Start the server and continuously handle new connections via the provided handler.
     * <br>
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    public void startAndWaitForConnections() {
        start();
        waitForConnections();
    }

    /**
     * Continuously handle new connections via the provided handler.
     * <br>
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    private void waitForConnections() {
        while (isRunning() && serverSocket != null) {
            try {
                Socket socket = serverSocket.accept();
                TcpSocketConnection connection = new TcpSocketConnection(socket, defaultConnectionLogger);
                if (this.connectionListener != null) {
                    this.connectionListener.accept(connection);
                }
            } catch (IOException e) {
                if (serverSocket.isClosed()) {
                    return;
                }
                if (isRunning()) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * Gracefully stops the server and closes all client connections
     * @return true, if the server was stopped or has been stopped
     */
    public boolean stop() {
        if (!isRunning()) {
            return true;
        }
        running.set(false);
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                //throw new RuntimeException(e);
                return false;
            }
        }
        return true;
    }
}
