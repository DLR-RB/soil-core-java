package soil.socket;

import java.io.IOException;
import java.net.Socket;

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
}
