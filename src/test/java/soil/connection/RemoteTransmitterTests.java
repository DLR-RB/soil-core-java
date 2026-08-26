package soil.connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import soil.data.Path;
import soil.data.SampleTree;
import soil.data.SubTree;
import soil.data.Value;
import soil.encoding.json.JsonEncoding;
import soil.messaging.Message;
import soil.messaging.MessageConnection;
import soil.utils.BidirectionalConnection;
import soil.utils.TestReceiver;

public class RemoteTransmitterTests {

    @Test
    void testReceiveSimpleMessage() {
        TestReceiver receiver = new TestReceiver();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection one = connection.one.apply(new JsonEncoding());
        MessageConnection two = connection.two.apply(new JsonEncoding());

        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, one);
        transmitter.setReceiver(receiver).join();

        SampleTree tree = new SampleTree(Value.of(123));
        Path path = Path.of("a", "b");

        two.accept(tree, path).join();

        assertEquals(1, receiver.getCount().join());
        SubTree<SampleTree> received = receiver.getLast().join();
        assertEquals(path, received.path());
        assertEquals(tree, received.tree());

        transmitter.shutdown();
        receiver.shutdown();
    }

    @Test
    void joinSeparateMessages() {
        TestReceiver receiver = new TestReceiver();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection one = connection.one.apply(new JsonEncoding());
        MessageConnection two = connection.two.apply(new JsonEncoding());

        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, one);
        transmitter.setReceiver(receiver).join();

        two.send(Message.tree(new SampleTree(Value.of(1)), Path.of("a", "b"), 123L, 2L)).join();
        two.send(Message.tree(new SampleTree(Value.of(2)), Path.of("a", "c"), 123L, 2L)).join();

        assertEquals(1, receiver.getCount().join());
        SubTree<SampleTree> received = receiver.getLast().join();
        assertEquals(received.path(), Path.of("a"));

        SampleTree expectedTree = new SampleTree(Map.of(
            "b", new SampleTree(Value.of(1)),
            "c", new SampleTree(Value.of(2))
        ));
        assertEquals(expectedTree, received.tree());

        transmitter.shutdown();
        receiver.shutdown();
    }
}
