package de.dlr.soil.interfaces.tcp;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.log.Logger;
import de.dlr.soil.log.OptionalLogger;

/**
 * TCP server exposing each connection as a StreamConnection
 */
public class TcpSocketServer {

    private final int requestedPort;
    private volatile @Nullable ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** The consumer of new incoming connections */
    private volatile @Nullable Consumer<TcpSocketConnection> connectionListener;

    /// The logger to use for internal messages
    private final @NotNull OptionalLogger log = new OptionalLogger();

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
     * @param logger The logger to use for internal messages and issues
     */
    public TcpSocketServer(int port, @Nullable Logger logger) {
        this.requestedPort = port;
        log.setLogger(logger);
    }

    /**
     * Get the current logger
     * @return The currently used logger
     */
    public @Nullable Logger getLogger() {
        return log.getLogger();
    }

    /**
     * Set the logger for internal messages.
     * @param logger The new logger to use
     */
    public void setLogger(@Nullable Logger logger) {
        log.setLogger(logger);
    }

    /**
     * Returns the actual port the server is listening on
     * @return the local port
     */
    public int getLocalPort() {
        ServerSocket socket = serverSocket;
        if (socket == null) {
            throw new IllegalStateException("Server not started yet");
        }
        return socket.getLocalPort();
    }

    /**
     * Wait for the local port until the socket is bound.
     * @return The local port, or -1 if the server did not start.
     */
    public int waitForPort() {
        int tries = 10;
        while (tries > 0) {
            ServerSocket socket = serverSocket;
            if (socket != null) {
                int port = socket.getLocalPort();
                if (port >= 0) {
                    return port;
                }
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return -1;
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
     * <br>
     * The TCP connections handed to the consumer inherit from `Actor`, so their life cycle needs to be managed.
     * When the connection is no longer needed, call `shutdown()` or `close()` to release the resources held by the actor.
     * It can then no longer be used, and can safely be garbage-collected.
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
        if (!open()) {
            return false;
        }
        Thread.startVirtualThread(this::waitForConnections);
        return true;
    }

    /**
     * Open the server socket
     * @return true, if the socket was opened
     */
    private synchronized boolean open() {
        if (isRunning()) {
            log.info("Server is already running");
            return false;
        }
        log.info("Starting server on port " + requestedPort);
        try {
            serverSocket = new ServerSocket(requestedPort);
        } catch (IOException e) {
            log.error("Failed to start on port " + requestedPort + ": " + e);
            return false;
        }
        running.set(true);

        log.info("Waiting for connections");
        return true;
    }

    /**
     * Start the server and continuously handle new connections via the provided handler.
     * <br>
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    public void startAndWaitForConnections() {
        if (open()) {
            waitForConnections();
        }
    }

    /**
     * Continuously handle new connections via the provided handler.
     * <br>
     * The handler will be called with each new connection.
     * The handler must not block, or no additional connections will be accepted until the handler finishes.
     */
    private void waitForConnections() {
        while (isRunning()) {
            ServerSocket server = serverSocket;
            if (server == null) {
                break;
            }
            try {
                Socket socket = server.accept();
                if (socket.isClosed()) {
                    serverSocket = null;
                    running.set(false);
                    break;
                }
                log.info("New connection from " + socket.getInetAddress());
                TcpSocketConnection connection = new TcpSocketConnection(socket, log.getLogger());
                final Consumer<TcpSocketConnection> consumer = this.connectionListener;
                if (consumer != null) {
                    consumer.accept(connection);
                } else {
                    log.warn("No handler registered for new connection");
                }
            } catch (IOException e) {
                if (server.isClosed()) {
                    if (!isRunning()) {
                        return; // Stopped by stop()
                    }
                    log.warn("Server closed due to error: " + e);
                    serverSocket = null;
                    running.set(false);
                    return;
                }
                if (isRunning()) {
                    log.error("Failed to accept connection: " + e);
                }
            }
        }
    }

    /**
     * Gracefully stops the server, so that no new connections are accepted.
     * <br>
     * Existing client connections are not closed, they must be closed individually.
     * @return true, if the server was stopped or has been stopped
     */
    public synchronized boolean stop() {
        if (!isRunning()) {
            log.warn("Server is already stopped");
            return true;
        }
        running.set(false);
        ServerSocket socket = serverSocket;
        if (socket != null) {
            if (!socket.isClosed()) {
                try {
                    log.info("Closing socket");
                    socket.close();
                } catch (IOException e) {
                    log.warn("Failed to close server socket: " + e);
                    return false;
                }
                log.info("Socket closed");
            }
            serverSocket = null;
        }
        log.info("Server stopped");
        return true;
    }
}
