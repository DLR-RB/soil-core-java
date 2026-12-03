package de.dlr.soil.stream;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.messaging.DecodedConnection;
import de.dlr.soil.messaging.Message;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The transport layer is assumed to deliver all messages (Messages.md, "Lossless delivery").
 * Data that arrives before the next layer is attached must therefore not be dropped,
 * e.g. when a server connects the layers of a new connection while the client already sends messages.
 */
class EarlyDataTests {

    private static final SyncByteLengthFraming FRAMING = new SyncByteLengthFraming();

    private static byte[] frame(byte... payload) {
        return FRAMING.encodeForStream(payload);
    }

    // MARK: DecodedStream

    @Test
    void framesReceivedBeforeTheReceiverIsSetAreDelivered() {
        DecodedLayerTests.RecordingStream stream = new DecodedLayerTests.RecordingStream();
        DecodedStream decoded = new DecodedStream(stream, new SyncByteLengthFraming());

        stream.receiver.accept(frame((byte) 1, (byte) 2));
        stream.receiver.accept(frame((byte) 3));
        decoded.getReceiver().join(); // Wait for the actor to process the bytes

        List<byte[]> frames = new CopyOnWriteArrayList<>();
        decoded.setReceiver(data -> {
            frames.add(data);
            return CompletableFuture.completedFuture(null);
        }).join();

        assertEquals(2, frames.size());
        assertArrayEquals(new byte[]{1, 2}, frames.get(0));
        assertArrayEquals(new byte[]{3}, frames.get(1));

        // Later frames are delivered directly
        stream.receiver.accept(frame((byte) 4));
        decoded.getReceiver().join();
        assertEquals(3, frames.size());
        decoded.close();
    }

    @Test
    void framesAreDeliveredInOrderToTheFirstReceiverOnly() {
        DecodedLayerTests.RecordingStream stream = new DecodedLayerTests.RecordingStream();
        DecodedStream decoded = new DecodedStream(stream, new SyncByteLengthFraming());
        stream.receiver.accept(frame((byte) 1));
        decoded.getReceiver().join();

        List<byte[]> first = new CopyOnWriteArrayList<>();
        decoded.setReceiver(data -> {
            first.add(data);
            return CompletableFuture.completedFuture(null);
        }).join();
        List<byte[]> second = new CopyOnWriteArrayList<>();
        decoded.setReceiver(data -> {
            second.add(data);
            return CompletableFuture.completedFuture(null);
        }).join();

        assertEquals(1, first.size());
        assertEquals(0, second.size());
        decoded.close();
    }

    // MARK: DecodedConnection

    @Test
    void messagesReceivedBeforeTheReceiverIsSetAreDelivered() throws Exception {
        DecodedLayerTests.LoopbackFrames frames = new DecodedLayerTests.LoopbackFrames();
        JsonEncoding encoding = new JsonEncoding();
        DecodedConnection connection = new DecodedConnection(frames, encoding);

        frames.receiver.accept(encoding.encode(Message.value(Value.of(1), Path.of("a"))));
        frames.receiver.accept(encoding.encode(Message.value(Value.of(2), Path.of("b"))));
        connection.getReceiver().join(); // Wait for the actor to process the frames

        List<Message> received = new CopyOnWriteArrayList<>();
        connection.setReceiver(message -> {
            received.add(message);
            return CompletableFuture.completedFuture(null);
        }).join();

        assertEquals(2, received.size());
        assertEquals(Path.of("a"), received.get(0).path());
        assertEquals(Path.of("b"), received.get(1).path());
        connection.close();
    }

    @Test
    void invalidMessagesReceivedEarlyAreSkipped() throws Exception {
        DecodedLayerTests.LoopbackFrames frames = new DecodedLayerTests.LoopbackFrames();
        JsonEncoding encoding = new JsonEncoding();
        DecodedConnection connection = new DecodedConnection(frames, encoding);

        frames.receiver.accept("not a message".getBytes());
        frames.receiver.accept(encoding.encode(Message.value(Value.of(2), Path.of("b"))));
        connection.getReceiver().join();

        List<Message> received = new CopyOnWriteArrayList<>();
        connection.setReceiver(message -> {
            received.add(message);
            return CompletableFuture.completedFuture(null);
        }).join();

        assertEquals(1, received.size());
        assertEquals(Path.of("b"), received.getFirst().path());
        connection.close();
    }

    @Test
    void earlyDataIsLimited() throws Exception {
        // Data is only buffered up to a limit, so that connections without a receiver can't exhaust the memory
        DecodedLayerTests.LoopbackFrames frames = new DecodedLayerTests.LoopbackFrames();
        DecodedConnection connection = new DecodedConnection(frames, new JsonEncoding());
        byte[] data = new byte[1 << 16];
        for (int i = 0; i < 100; i++) {
            frames.receiver.accept(data);
        }
        connection.getReceiver().join();

        List<Message> received = new CopyOnWriteArrayList<>();
        connection.setReceiver(message -> {
            received.add(message);
            return CompletableFuture.completedFuture(null);
        }).join();
        // The data are no valid messages, so nothing is delivered. This only checks that it doesn't fail
        assertTrue(received.isEmpty());
        connection.close();
    }
}
