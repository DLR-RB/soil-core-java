package soil.interfaces.tcp;

import java.io.IOException;
import java.net.Socket;

import org.jetbrains.annotations.Nullable;

import soil.log.Logger;

/**
 * TCP client exposing a connected StreamConnection
 */
public class TcpSocketClient {

    private final String host;
    private final int port;

    /**
     * Create a TCP client to connect
     * @param host The host of the socket to connect to
     * @param port The port of the socket
     */
    public TcpSocketClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /**
     * Connect to server and get the connection
     * @return The stream connection for the socket
     * @throws IOException The error if the connection fails.
     */
    public TcpSocketConnection connect() throws IOException {
        return connect(null);
    }

    /**
     * Connect to server and get the connection
     * @param log The logger to use for the connection.
     * @return The stream connection for the socket
     * @throws IOException The error if the connection fails.
     */
    public TcpSocketConnection connect(@Nullable Logger log) throws IOException {
        Socket socket = new Socket(host, port);
        return new TcpSocketConnection(socket, log);
    }
}
