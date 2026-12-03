package de.dlr.soil.components;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import de.dlr.soil.connection.RemoteObservable;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.utils.BidirectionalConnection;

class BasicReceiver implements Receiver {

    Path receivedPath = null;

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        receivedPath = path;
        return CompletableFuture.completedFuture(null);
    }
}

public class RemoteObservableTest {

    /**
     * Ensure that a subscription to a path will be informed
     * if a message is received containing a child matching that path.
     *
     * @throws ExecutionException,InterruptedException if a future could not be awaited
     */
    @Test
    void testSubscriptionToMessageChild() throws ExecutionException, InterruptedException {
        BidirectionalConnection connection = new BidirectionalConnection();

        // Client side: Treat the other side as an observable
        MessageConnection connectionToRemote = connection.one.apply(new JsonEncoding());
        RemoteObservable observable = new RemoteObservable(connectionToRemote);

        // Forward data from the remote to the subscriber
        BasicReceiver subscriber = new BasicReceiver();
        observable.setReceiver(subscriber).join();
        observable.subscribe(Path.of("some", "path"), 0L).get();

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
