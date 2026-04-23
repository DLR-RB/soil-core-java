package soil.components;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import soil.connection.RemoteObservable;
import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.transport.MessageConnection;
import soil.transport.json.JsonEncoding;
import soil.utils.BidirectionalConnection;

class BasicReceiver implements Receiver {

    boolean didReceiveData = false;

    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        didReceiveData = true;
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

        // Client: Wrap one side with JSON encoding and connect RemoteStorage
        MessageConnection connectionToRemote = connection.one.apply(new JsonEncoding());
        RemoteObservable observable = new RemoteObservable(connectionToRemote);

        BasicReceiver rootReceiver = new BasicReceiver();
        Subscription rootSubscription = observable.subscribe(rootReceiver);
        rootSubscription.include(Path.of("some"), 0l).get();

        BasicReceiver childReceiver = new BasicReceiver();
        Subscription childSubscription = observable.subscribe(childReceiver);
        childSubscription.include(Path.of("some", "path"), 0l).get();

        Message message = new Message(
            MessageType.DATA,
            Path.of("some"),
            new SampleTree(
                List.of(new Sample(Value.of(123), Instant.now())),
                Map.of("path", new SampleTree(
                    List.of(new Sample(Value.of(234), Instant.now()))
                ))
            ),
            null, null, null, null, null);
        observable.didReceive(message);

        assertEquals(true, rootReceiver.didReceiveData);
        assertEquals(true, childReceiver.didReceiveData);
    }
}
