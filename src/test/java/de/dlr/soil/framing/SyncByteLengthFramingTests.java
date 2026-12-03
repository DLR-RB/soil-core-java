package de.dlr.soil.framing;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the sync byte framing, as specified in Framing.md.
 */
class SyncByteLengthFramingTests {

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private static final byte[] PAYLOAD = bytes(0x00, 0x00, 0x01, 0x01, 0x54);
    private static final byte[] FRAME = bytes(0xAA, 0x55, 0x00, 0x05, 0x00, 0x00, 0x01, 0x01, 0x54);

    @Test
    void specificationExample() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        assertArrayEquals(FRAME, framing.encodeForStream(PAYLOAD));

        List<byte[]> decoded = framing.processStreamBytes(FRAME);
        assertEquals(1, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.getFirst());
        assertEquals(0, framing.bufferedBytes());
    }

    @Test
    void lengthIsBigEndianUnsigned() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        byte[] payload = new byte[0x1FF];
        byte[] frame = framing.encodeForStream(payload);
        assertEquals((byte) 0x01, frame[2]);
        assertEquals((byte) 0xFF, frame[3]);

        byte[] max = new byte[65_535];
        byte[] maxFrame = framing.encodeForStream(max);
        assertEquals((byte) 0xFF, maxFrame[2]);
        assertEquals((byte) 0xFF, maxFrame[3]);
        List<byte[]> decoded = framing.processStreamBytes(maxFrame);
        assertEquals(1, decoded.size());
        assertEquals(65_535, decoded.getFirst().length);
    }

    @Test
    void emptyPayload() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        byte[] frame = framing.encodeForStream(new byte[0]);
        assertArrayEquals(bytes(0xAA, 0x55, 0x00, 0x00), frame);
        List<byte[]> decoded = framing.processStreamBytes(frame);
        assertEquals(1, decoded.size());
        assertEquals(0, decoded.getFirst().length);
    }

    @Test
    void oversizedPayloadIsRejectedBySender() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming(bytes(0xAA, 0x55), 10);
        assertThrows(FramingException.class, () -> framing.encodeForStream(new byte[11]));
        assertThrows(FramingException.class, () -> new SyncByteLengthFraming().encodeForStream(new byte[65_536]));
    }

    @Test
    void byteByByteDelivery() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        List<byte[]> decoded = new ArrayList<>();
        for (byte b : concat(FRAME, FRAME)) {
            decoded.addAll(framing.processStreamBytes(new byte[]{b}));
        }
        assertEquals(2, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.get(0));
        assertArrayEquals(PAYLOAD, decoded.get(1));
    }

    @Test
    void trailingPartialSyncIsKept() {
        // "the buffered bytes are discarded, except for the last bytes that match the start of the SYNC sequence"
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        assertTrue(framing.processStreamBytes(bytes(0x01, 0x02, 0x03, 0x04, 0xAA)).isEmpty());
        assertEquals(1, framing.bufferedBytes());
        List<byte[]> decoded = framing.processStreamBytes(bytes(0x55, 0x00, 0x05, 0x00, 0x00, 0x01, 0x01, 0x54));
        assertEquals(1, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.getFirst());
    }

    @Test
    void longSyncSequenceSplitAcrossChunks() {
        byte[] sync = bytes(0x01, 0x02, 0x03, 0x04);
        SyncByteLengthFraming framing = new SyncByteLengthFraming(sync, 100);
        byte[] frame = framing.encodeForStream(PAYLOAD);
        // Junk, then the first three sync bytes
        assertTrue(framing.processStreamBytes(bytes(0x09, 0x01, 0x09, 0x01, 0x02, 0x03)).isEmpty());
        assertEquals(3, framing.bufferedBytes());
        List<byte[]> decoded = framing.processStreamBytes(java.util.Arrays.copyOfRange(frame, 3, frame.length));
        assertEquals(1, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.getFirst());
    }

    @Test
    void junkWithoutSyncIsDiscarded() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        assertTrue(framing.processStreamBytes(new byte[1000]).isEmpty());
        assertEquals(0, framing.bufferedBytes());
        assertTrue(framing.processStreamBytes(bytes(0x01)).isEmpty());
        assertEquals(0, framing.bufferedBytes());
    }

    @Test
    void junkBeforeFrame() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        List<byte[]> decoded = framing.processStreamBytes(concat(bytes(0x12, 0xAA, 0x34, 0x55), FRAME));
        assertEquals(1, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.getFirst());
    }

    @Test
    void oversizedLengthResynchronizes() {
        // "If LENGTH exceeds the maximum payload length, then the SYNC sequence is not the start of a valid frame.
        //  Discard its first byte, and continue with step 1."
        SyncByteLengthFraming framing = new SyncByteLengthFraming(bytes(0xAA, 0x55), 10);
        byte[] data = concat(bytes(0xAA, 0x55, 0xFF, 0xFF), FRAME);
        List<byte[]> decoded = framing.processStreamBytes(data);
        assertEquals(1, decoded.size());
        assertArrayEquals(PAYLOAD, decoded.getFirst());
    }

    @Test
    void payloadContainingSync() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        byte[] payload = bytes(0xAA, 0x55, 0x00, 0x01, 0xAA, 0x55);
        byte[] stream = concat(framing.encodeForStream(payload), framing.encodeForStream(PAYLOAD));
        List<byte[]> decoded = framing.processStreamBytes(stream);
        assertEquals(2, decoded.size());
        assertArrayEquals(payload, decoded.get(0));
        assertArrayEquals(PAYLOAD, decoded.get(1));
    }

    @Test
    void multipleFramesInOneChunkAndSplitHeader() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming();
        byte[] stream = concat(FRAME, FRAME, FRAME);
        List<byte[]> decoded = new ArrayList<>(framing.processStreamBytes(java.util.Arrays.copyOfRange(stream, 0, 21)));
        assertEquals(2, decoded.size());
        decoded.addAll(framing.processStreamBytes(java.util.Arrays.copyOfRange(stream, 21, stream.length)));
        assertEquals(3, decoded.size());
    }

    @Test
    void inputLargerThanBufferIsProcessedInParts() {
        // "If more data is received than fits into the buffer, then it is processed in parts"
        SyncByteLengthFraming framing = new SyncByteLengthFraming(bytes(0xAA, 0x55), 10);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int frames = 100;
        for (int i = 0; i < frames; i++) {
            out.writeBytes(framing.encodeForStream(bytes(i, i, i)));
        }
        List<byte[]> decoded = framing.processStreamBytes(out.toByteArray());
        assertEquals(frames, decoded.size());
        for (int i = 0; i < frames; i++) {
            assertArrayEquals(bytes(i, i, i), decoded.get(i));
        }
    }

    @Test
    void randomChunkingAcrossBufferWrapAround() {
        SyncByteLengthFraming framing = new SyncByteLengthFraming(bytes(0xAA, 0x55), 50);
        Random random = new Random(42);
        List<byte[]> payloads = new ArrayList<>();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < 500; i++) {
            byte[] payload = new byte[random.nextInt(51)];
            random.nextBytes(payload);
            payloads.add(payload);
            out.writeBytes(framing.encodeForStream(payload));
        }
        byte[] stream = out.toByteArray();
        List<byte[]> decoded = new ArrayList<>();
        int index = 0;
        while (index < stream.length) {
            int length = Math.min(stream.length - index, 1 + random.nextInt(200));
            decoded.addAll(framing.processStreamBytes(java.util.Arrays.copyOfRange(stream, index, index + length)));
            index += length;
        }
        assertEquals(payloads.size(), decoded.size());
        for (int i = 0; i < payloads.size(); i++) {
            assertArrayEquals(payloads.get(i), decoded.get(i), "Frame " + i);
        }
    }

    @Test
    void invalidConfigurationIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SyncByteLengthFraming(new byte[0], 10));
        assertThrows(IllegalArgumentException.class, () -> new SyncByteLengthFraming(bytes(0xAA), 0));
        assertThrows(IllegalArgumentException.class, () -> new SyncByteLengthFraming(bytes(0xAA), 65_536));
    }
}
