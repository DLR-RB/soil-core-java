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
    void separateMessagesAreForwardedIndependently() {
        TestReceiver receiver = new TestReceiver();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection one = connection.one.apply(new JsonEncoding());
        MessageConnection two = connection.two.apply(new JsonEncoding());

        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, one);
        transmitter.setReceiver(receiver).join();

        two.send(Message.tree(new SampleTree(Value.of(1)), Path.of("a", "b"))).join();
        two.send(Message.tree(new SampleTree(Value.of(2)), Path.of("a", "c"))).join();

        waitForCount(receiver, 2);
        transmitter.shutdown();
        receiver.shutdown();
    }

    @Test
    void messagesWithIdAreNotForwarded() throws InterruptedException {
        // Only requests have responses, so a transmitter doesn't expect messages with an id
        TestReceiver receiver = new TestReceiver();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection one = connection.one.apply(new JsonEncoding());
        MessageConnection two = connection.two.apply(new JsonEncoding());

        RemoteTransmitter transmitter = new RemoteTransmitter(receiver, one);
        transmitter.setReceiver(receiver).join();

        two.send(Message.tree(new SampleTree(Value.of(1)), Path.of("a", "b"), 123L, 2L)).join();
        two.send(Message.tree(new SampleTree(Value.of(2)), Path.of("a", "c"), 123L, 2L)).join();
        two.send(Message.tree(new SampleTree(Value.of(3)), Path.of("a", "d"), 124L, null)).join();

        Thread.sleep(200);
        assertEquals(0, receiver.getCount().join());

        transmitter.shutdown();
        receiver.shutdown();
    }

    private static void waitForCount(TestReceiver receiver, int count) {
        long deadline = System.currentTimeMillis() + 5000;
        while (receiver.getCount().join() < count && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        assertEquals(count, receiver.getCount().join());
    }
}
