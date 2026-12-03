package de.dlr.soil.stream;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.FrameReceiver;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.messaging.DecodedConnection;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the layers that apply framing (DecodedStream) and encodings (DecodedConnection).
 */
class DecodedLayerTests {

    /** A stream that records sent bytes, and allows injecting received bytes */
    static final class RecordingStream implements StreamConnection {
        final List<byte[]> sent = new CopyOnWriteArrayList<>();
        volatile StreamReceiver receiver;

        @Override
        public @NotNull CompletableFuture<Void> send(byte @NotNull [] bytes) {
            sent.add(bytes);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Void> setReceiver(@Nullable StreamReceiver receiver) {
            this.receiver = receiver;
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<@Nullable StreamReceiver> getReceiver() {
            return CompletableFuture.completedFuture(receiver);
        }

        @Override public boolean isOpen() { return true; }
        @Override public void onClose(@Nullable Runnable callback) { }
        @Override public void close() { }
    }

    /** A frame connection that loops all sent frames back as received frames */
    static final class LoopbackFrames implements FrameConnection {
        final List<byte[]> sent = new CopyOnWriteArrayList<>();
        volatile FrameReceiver receiver;

        @Override
        public @NotNull CompletableFuture<Void> send(byte @NotNull [] message) {
            sent.add(message);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Void> setReceiver(@Nullable FrameReceiver receiver) {
            this.receiver = receiver;
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<@Nullable FrameReceiver> getReceiver() {
            return CompletableFuture.completedFuture(receiver);
        }

        @Override public boolean isOpen() { return true; }
        @Override public void onClose(@Nullable Runnable callback) { }
        @Override public void close() { }
    }

    // MARK: DecodedStream

    @Test
    void streamFramesAndDeframes() {
        RecordingStream stream = new RecordingStream();
        DecodedStream decoded = new DecodedStream(stream, new SyncByteLengthFraming());
        List<byte[]> frames = new CopyOnWriteArrayList<>();
        decoded.setReceiver(data -> {
            frames.add(data);
            return CompletableFuture.completedFuture(null);
        }).join();

        decoded.send(new byte[]{1, 2, 3}).join();
        assertEquals(1, stream.sent.size());
        assertArrayEquals(new byte[]{(byte) 0xAA, 0x55, 0, 3, 1, 2, 3}, stream.sent.getFirst());

        // Deliver the frame back in two parts
        byte[] frame = stream.sent.getFirst();
        stream.receiver.accept(java.util.Arrays.copyOfRange(frame, 0, 3));
        stream.receiver.accept(java.util.Arrays.copyOfRange(frame, 3, frame.length));
        decoded.getReceiver().join(); // Wait for the actor to process the received bytes
        assertEquals(1, frames.size());
        assertArrayEquals(new byte[]{1, 2, 3}, frames.getFirst());
        decoded.close();
    }

    @Test
    void streamReportsOversizedFrames() {
        RecordingStream stream = new RecordingStream();
        DecodedStream decoded = new DecodedStream(stream, new SyncByteLengthFraming(new byte[]{1}, 4));
        CompletableFuture<Void> result = decoded.send(new byte[5]);
        CompletionException e = assertThrows(CompletionException.class, result::join);
        assertInstanceOf(de.dlr.soil.framing.FramingException.class, e.getCause());
        assertTrue(stream.sent.isEmpty());
        decoded.close();
    }

    // MARK: DecodedConnection

    @Test
    void receiverMayWaitForOwnReply() {
        // A receiver whose future completes only after a reply was sent over the same connection
        LoopbackFrames frames = new LoopbackFrames();
        DecodedConnection connection = new DecodedConnection(frames, new JsonEncoding());
        connection.setReceiver(message -> connection.send(Message.value(Value.of("reply"), Path.of("r")))).join();

        byte[] request = new JsonEncoding().encode(Message.request(Path.of("a")));
        frames.receiver.accept(request).orTimeout(5, TimeUnit.SECONDS).join();
        assertEquals(1, frames.sent.size());
        connection.close();
    }

    @Test
    void decodingFailureDoesNotStopConnection() {
        LoopbackFrames frames = new LoopbackFrames();
        DecodedConnection connection = new DecodedConnection(frames, new JsonEncoding());
        List<Message> received = new CopyOnWriteArrayList<>();
        connection.setReceiver(message -> {
            received.add(message);
            return CompletableFuture.completedFuture(null);
        }).join();

        frames.receiver.accept("{invalid".getBytes(StandardCharsets.UTF_8)).join();
        frames.receiver.accept(new byte[]{(byte) 0xFF, 0x00}).join();
        frames.receiver.accept("{\"value\":1}".getBytes(StandardCharsets.UTF_8)).join();
        assertEquals(1, received.size());
        connection.close();
    }

    @Test
    void encodingFailureIsReported() {
        LoopbackFrames frames = new LoopbackFrames();
        MessageEncoding failing = new MessageEncoding() {
            @Override
            public byte @NotNull [] encode(@NotNull Message message) {
                throw new IllegalArgumentException("Can't encode");
            }

            @Override
            public @NotNull Message decode(byte @NotNull [] data) {
                throw new IllegalArgumentException("Can't decode");
            }
        };
        MessageConnection connection = new DecodedConnection(frames, failing);
        CompletableFuture<Void> result = connection.send(Message.request(Path.of("a")));
        assertThrows(CompletionException.class, result::join);
        assertTrue(frames.sent.isEmpty());
        connection.close();
    }

    @Test
    void messagesAreForwardedInOrder() {
        LoopbackFrames frames = new LoopbackFrames();
        DecodedConnection connection = new DecodedConnection(frames, new JsonEncoding());
        List<Long> ids = new CopyOnWriteArrayList<>();
        connection.setReceiver(message -> {
            ids.add(message.id());
            return CompletableFuture.completedFuture(null);
        }).join();
        JsonEncoding encoding = new JsonEncoding();
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (long i = 0; i < 100; i++) {
            futures.add(frames.receiver.accept(encoding.encode(Message.request(Path.of(), null, null, null, null, i))));
        }
        futures.forEach(CompletableFuture::join);
        for (int i = 0; i < 100; i++) {
            assertEquals((long) i, ids.get(i));
        }
        connection.close();
    }
}
