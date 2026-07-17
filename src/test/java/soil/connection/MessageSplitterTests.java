package soil.connection;

import org.junit.jupiter.api.Test;

import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.SubTree;
import soil.primitives.Timestamp;
import soil.primitives.Value;
import soil.transport.MessageConnection;
import soil.transport.json.JsonEncoding;
import soil.utils.BidirectionalConnection;
import soil.utils.TestMessageReceiver;
import soil.utils.TestReceiver;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;


public class MessageSplitterTests {

    @Test
    void splitTree() {
        SampleTree tree = new SampleTree(
                List.of(new Sample(Value.of("a"), Timestamp.fromUnix(0))),
                Map.of("b", new SampleTree(
                                List.of(new Sample(Value.of("b"), Timestamp.fromUnix(2))),
                                Map.of("c", new SampleTree(Value.of("c"), Timestamp.fromUnix(3)))
                        ),
                        "d", new SampleTree(Value.of("d"), Timestamp.fromUnix(4))
                )
        );

        BidirectionalConnection connections = new BidirectionalConnection();
        MessageConnection connection = connections.one.apply(new JsonEncoding());
        MessageConnection receivingConnection = connections.two.apply(new JsonEncoding());

        TestMessageReceiver receiver = new TestMessageReceiver();
        receivingConnection.setReceiver(receiver).join();

        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        splitter.send(Message.tree(tree, Path.of("xyz"))).join();

        assertEquals(4, receiver.getCount().join());
    }

    @Test
    void sendMultipleMessages() {
        SampleTree tree = new SampleTree(
                List.of(new Sample(Value.of("a"), Timestamp.fromUnix(1))),
                Map.of("b", new SampleTree(
                                List.of(new Sample(Value.of("b"), Timestamp.fromUnix(2))),
                                Map.of("c", new SampleTree(
                                                Value.of("c"),
                                                Timestamp.fromUnix(3)
                                        )
                                )
                        ),
                        "d", new SampleTree(Value.of("d"), Timestamp.fromUnix(4))
                )
        );

        BidirectionalConnection connections = new BidirectionalConnection();

        // Create the connection that sends the batched messages
        MessageConnection connection = connections.one.apply(new JsonEncoding());
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        // Create the receiver that recombines them
        MessageConnection receivingConnection = connections.two.apply(new JsonEncoding());
        TestReceiver receiver = new TestReceiver();
        RemoteTransmitter combiner =
                new RemoteTransmitter(receiver, receivingConnection, 1.5);

        Path path = Path.of("xyz");

        // Send the samples of A
        SampleTree treeA = new SampleTree(tree.samples());
        splitter.send(Message.tree(treeA, path, 123l, 3l)).join();

        // Send the tree at B, including C
        splitter.send(
                Message.tree(tree.children().get("b"), path.appending("b"), 123l, 3l)
        ).join();

        // Send D
        splitter.send(
                Message.tree(
                        tree.children().get("d"),
                        path.appending("d"),
                        123l,
                        3l
                )
        ).join();

        assertEquals(1, receiver.getCount().join());

        SubTree received = receiver.getLast().join();
        assertNotNull(received);

        assertTrue(received.tree().equals(tree));
        assertEquals(path, received.path());

        // Use variable to prevent warning
        combiner.setReceiver(receiver);
    }

    @Test
    void recombineMessages() {
        SampleTree tree = new SampleTree(
                List.of(new Sample(Value.of("a"), Timestamp.fromUnix(1))),
                Map.of("b", new SampleTree(
                                List.of(new Sample(Value.of("b"), Timestamp.fromUnix(2))),
                                Map.of("c", new SampleTree(Value.of("c"), Timestamp.fromUnix(3)))
                        ),
                        "d", new SampleTree(Value.of("d"), Timestamp.fromUnix(4))
                )
        );

        BidirectionalConnection connections = new BidirectionalConnection();

        // Create the connection that sends the batched messages
        MessageConnection connection = connections.one.apply(new JsonEncoding());
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        // Create the receiver that recombines them
        MessageConnection receivingConnection = connections.two.apply(new JsonEncoding());
        TestReceiver receiver = new TestReceiver();
        RemoteTransmitter combiner =
                new RemoteTransmitter(receiver, receivingConnection, 1.5);

        Path path = Path.of("xyz");

        splitter.send(Message.tree(tree, path)).join();

        assertEquals(1, receiver.getCount().join());

        SubTree received = receiver.getLast().join();
        assertNotNull(received);

        assertEquals(path, received.path());
        assertTrue(received.tree().equals(tree));

        // Use variable to prevent warning
        combiner.setReceiver(receiver);
    }
}