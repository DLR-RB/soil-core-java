package soil.interfaces.udp;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import soil.connection.RemoteTransmitter;
import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Value;
import soil.encoding.json.JsonEncoding;
import soil.messaging.MessageConnection;


public class UdpTests {

    @Test
    void testCreateUdpConnection() throws ExecutionException, InterruptedException, TimeoutException {
        SampleTree expectedTree = new SampleTree(
                new Sample(Value.of(123)),
                Map.of("child", new SampleTree(Value.of(234)))
        );
        Path expectedPath = new Path("a", "path");

        try (UdpSocket alice = new UdpSocket(44444)) {
            CompletableFuture<RemoteTransmitter> toBobFuture = new CompletableFuture<>();
            CompletableFuture<Void> didReceiveFromBob = new CompletableFuture<>();
            alice.onConnection(connection -> {
                MessageConnection conn = connection.apply(new JsonEncoding());
                RemoteTransmitter fromBob = new RemoteTransmitter(null, conn);
                fromBob.setReceiver((tree, path) -> {
                    assertEquals(tree, expectedTree);
                    assertEquals(path, expectedPath);
                    didReceiveFromBob.complete(null);
                    return CompletableFuture.completedFuture(null);
                });
                toBobFuture.complete(fromBob);
            });
            try (UdpSocket bob = new UdpSocket(44445)) {
                MessageConnection connectionToAlice = bob.connect("localhost", 44444)
                    .apply(new JsonEncoding());
                RemoteTransmitter toAlice = new RemoteTransmitter(null, connectionToAlice);
                CompletableFuture<Void> didReceiveFromAlice = new CompletableFuture<>();
                toAlice.setReceiver((tree, path) -> {
                    assertEquals(tree, expectedTree);
                    assertEquals(path, expectedPath);
                    didReceiveFromAlice.complete(null);
                    return CompletableFuture.completedFuture(null);
                });
                // Send the data to Bob, which should create the connection
                toAlice.accept(expectedTree, expectedPath).join();
                didReceiveFromBob.get(1, TimeUnit.SECONDS);


                RemoteTransmitter toBob = toBobFuture.get(1, TimeUnit.SECONDS);
                toBob.accept(expectedTree, expectedPath).join();
                didReceiveFromAlice.get(1, TimeUnit.SECONDS);

                toAlice.shutdown();
                toBob.shutdown();
            }
        } catch (SocketException e) {
            fail("Failed to open UDP socket: " + e);
        }
    }
}
