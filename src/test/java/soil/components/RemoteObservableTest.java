package soil.components;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import soil.connection.RemoteObservable;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.transport.MessageConnection;
import soil.transport.json.JsonEncoding;
import soil.utils.BidirectionalConnection;

class BasicReceiver implements Receiver {

    Path receivedPath = null;

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        receivedPath = path;
        System.out.print(tree);
        return CompletableFuture.completedFuture(null);
    }
}

public class RemoteObservableTest {

    /**
     * Ensure that a subscription to a path will be informed
     * if a message is received containing a child matching that path.
     *
     * @throws Exception
     */
    @Test
    void testSubscriptionToMessageChild() throws Exception {
        BidirectionalConnection connection = new BidirectionalConnection();

        // Client side: Treat the other side as an observable
        MessageConnection connectionToRemote = connection.one.apply(new JsonEncoding());
        RemoteObservable observable = new RemoteObservable(connectionToRemote);

        // Forward data from the remote to the subscriber
        BasicReceiver subscriber = new BasicReceiver();
        observable.setReceiver(subscriber).join();
        observable.subscribe(Path.of("some", "path"), 0l).get();

        // Show data to the observable and ensure that it arrives
        MessageConnection connectionToClient = connection.two.apply(new JsonEncoding());
        connectionToClient.accept(new SampleTree(
                List.of(new Sample(Value.of(123), Instant.now())),
                Map.of("path", new SampleTree(
                    List.of(new Sample(Value.of(234), Instant.now()))
                ))
            ), Path.of("some")).join();

        assertEquals(Path.of("some", "path"), subscriber.receivedPath);
    }
}
