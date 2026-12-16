// The smallest SOIL program: send a value over a network connection, and receive it.
//
// Run it from the repository root, with the library jar (see ../quickstart.md):
//   java -cp target/soil-core.jar src/documentation/examples/HelloSoil.java

package de.dlr.soil.examples;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.connection.RemoteTransmitter;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.interfaces.tcp.TcpSocketClient;
import de.dlr.soil.interfaces.tcp.TcpSocketServer;
import de.dlr.soil.messaging.MessageConnection;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class HelloSoil {

    public static void main(String[] args) throws Exception {
        // ----- Receiving side -----

        // A receiver is anything that takes data. This one prints it.
        CompletableFuture<Void> received = new CompletableFuture<>();
        Receiver printer = (data, path) -> {
            System.out.println("Received at " + path + ": " + data.newestSample().value());
            received.complete(null);
            return CompletableFuture.completedFuture(null);
        };

        // Wait for connections, and pass everything that arrives to the printer
        TcpSocketServer server = new TcpSocketServer(0); // 0: use any free port
        server.onConnection(socket -> {
            // TCP transports bytes. Framing splits them into messages, which are written as JSON.
            MessageConnection connection = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
            new RemoteTransmitter(printer, connection);
        });
        server.start();

        // ----- Sending side -----

        // Connect to the server, using the same framing and encoding
        MessageConnection connection = new TcpSocketClient("localhost", server.waitForPort())
            .connect()
            .apply(new SyncByteLengthFraming())
            .apply(new JsonEncoding());

        // Send a value. The path says what the value is: the temperature in the room.
        connection.acceptCurrent(Value.of(21.5), Path.of("room", "temperature")).join();

        // ----- Done -----

        received.get(5, TimeUnit.SECONDS); // Don't exit before the value has arrived
        connection.close();
        server.stop();
    }
}
