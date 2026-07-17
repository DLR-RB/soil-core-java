package soil.connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.primitives.SubTree;
import soil.primitives.Value;
import soil.transport.MessageConnection;
import soil.transport.json.JsonEncoding;
import soil.utils.BidirectionalConnection;
import soil.utils.TestReceiver;

public class RemoteTransmitterTests {

    @Test
    void testReceiveSimpleMessage() throws InterruptedException {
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
        SubTree received = receiver.getLast().join();
        assertEquals(path, received.path());
        System.out.print(tree.fullContentDescription());
        System.out.print(received.tree().fullContentDescription());
        assertEquals(tree, received.tree());
    }

    @Test
    void joinSeparateMessages() {
        TestReceiver receiver = new TestReceiver();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection one = connection.one.apply(new JsonEncoding());
        MessageConnection two = connection.two.apply(new JsonEncoding());

        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, one);
        transmitter.setReceiver(receiver).join();

        two.send(Message.tree(new SampleTree(Value.of(1)), Path.of("a", "b"), 123l, 2l)).join();
        two.send(Message.tree(new SampleTree(Value.of(2)), Path.of("a", "c"), 123l, 2l)).join();

        assertEquals(1, receiver.getCount().join());
        SubTree received = receiver.getLast().join();
        assertEquals(Path.of("a"), received.path());

        SampleTree expectedTree = new SampleTree(Map.of(
            "b", new SampleTree(Value.of(1)),
            "c", new SampleTree(Value.of(2))
        ));
        assertEquals(expectedTree, received.tree());
    }
}
