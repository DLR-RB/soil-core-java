package de.dlr.soil.connection;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.SubTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.utils.BidirectionalConnection;
import de.dlr.soil.utils.TestMessageReceiver;
import de.dlr.soil.utils.TestReceiver;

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

        splitter.shutdown();
    }

    @Test
    void splitDataIsSentAsIndependentMessages() {
        // Data that is not a response is split into messages without an id or count,
        // which are processed independently of each other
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
        MessageConnection connection = connections.one.apply(new JsonEncoding());
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        MessageConnection receivingConnection = connections.two.apply(new JsonEncoding());
        TestReceiver receiver = new TestReceiver();
        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, receivingConnection);

        Path path = Path.of("xyz");
        splitter.send(Message.tree(tree, path)).join();

        assertEquals(4, receiver.getCount().join());
        splitter.shutdown();
        receiver.shutdown();
        transmitter.shutdown();
    }
}
