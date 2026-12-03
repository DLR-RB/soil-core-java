package de.dlr.soil.framing;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.utils.ByteRingBuffer;

/**
 * A frame encoding that uses sync bytes and a 2-byte length indicator to package messages in frames.
 * Note: Maximum message size is 65_535 bytes.
 */
public class SyncByteLengthFraming implements StreamFraming {

    private final byte[] syncBytes;
    private final int maxPayloadLength;
    private final ByteRingBuffer ring;
    private final int headerSize;

    /**
     * Create a framing processor.
     * <br>
     * The buffer size will hold two complete frames plus 1 byte.
     *
     * @param syncBytes The sync bytes used for frames
     * @param maxPayloadLength Maximum length of a message in the frame
     */
    public SyncByteLengthFraming(byte @NotNull [] syncBytes, int maxPayloadLength) {
        if (syncBytes.length == 0)
            throw new IllegalArgumentException("syncBytes must not be empty");
        if (maxPayloadLength <= 0 || maxPayloadLength > 65_535)
            throw new IllegalArgumentException("maxPayloadLength must be between 1 and 65_535");

        this.syncBytes = syncBytes.clone();
        this.maxPayloadLength = maxPayloadLength;
        this.headerSize = syncBytes.length + 2;

        int ringBufferSize = (maxPayloadLength + syncBytes.length + 2) * 2 + 1;
        this.ring = new ByteRingBuffer(ringBufferSize);
    }

    /**
     * Create a framing with sync bytes `[0xAA, 0x55]` and maximum length `65535`.
     */
    public SyncByteLengthFraming() {
        this(new byte[]{(byte) 0xAA, 0x55}, 65_535);
    }

    /**
     * Number of bytes currently buffered
     * @return The number of buffered bytes
     */
    public int bufferedBytes() {
        return ring.available();
    }

    // MARK: StreamFraming

    @Override
    public byte @NotNull [] encodeForStream(byte @NotNull [] message) throws FramingException {
        if (message.length > maxPayloadLength) {
            throw new FramingException("Payload of " + message.length
                    + " bytes exceeds the maximum length of " + maxPayloadLength + " bytes");
        }

        byte[] framed = new byte[headerSize + message.length];
        System.arraycopy(syncBytes, 0, framed, 0, syncBytes.length);
        framed[syncBytes.length] = (byte) ((message.length >> 8) & 0xFF);
        framed[syncBytes.length + 1] = (byte) (message.length & 0xFF);
        System.arraycopy(message, 0, framed, headerSize, message.length);
        return framed;
    }

    @Override
    public @NotNull List<byte @NotNull []> processStreamBytes(byte @NotNull [] data) {
        List<byte[]> messages = new ArrayList<>();
        int offset = 0;
        // Process the data in parts, if it doesn't fit into the buffer.
        // After all complete frames are extracted, the buffer contains less than one frame,
        // so there is always space for more data.
        do {
            offset += ring.add(data, offset, data.length - offset);
            extractFrames(messages);
        } while (offset < data.length);
        return messages;
    }

    private void extractFrames(List<byte[]> messages) {
        while (true) {
            // 1. Search for the sync sequence
            int syncOffset = ring.findSequence(syncBytes);
            if (syncOffset < 0) {
                // Keep only trailing bytes that match the start of the sync sequence
                ring.discard(ring.available() - partialSyncSuffixLength());
                return;
            }
            // 2. Discard all bytes before the sync sequence
            ring.discard(syncOffset);

            // 3. Wait for the sync sequence and the length
            if (ring.available() < headerSize) {
                return;
            }
            int msb = ring.peek(syncBytes.length) & 0xFF;
            int lsb = ring.peek(syncBytes.length + 1) & 0xFF;
            int length = (msb << 8) | lsb;

            // 4. Invalid length: The sync sequence is not the start of a frame
            if (length > maxPayloadLength) {
                ring.discard(1);
                continue;
            }

            // 5. Wait for the complete payload
            if (ring.available() < headerSize + length) {
                return;
            }

            // 6. Remove the frame and pass the payload on
            ring.discard(headerSize);
            messages.add(ring.readBytes(length));
        }
    }

    /**
     * The number of bytes at the end of the buffer, which match the start of the sync sequence.
     * These bytes may be the start of a frame continuing in the next received data.
     */
    private int partialSyncSuffixLength() {
        int available = ring.available();
        for (int length = Math.min(syncBytes.length - 1, available); length > 0; length--) {
            boolean matches = true;
            for (int i = 0; i < length; i++) {
                if (ring.peek(available - length + i) != syncBytes[i]) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return length;
            }
        }
        return 0;
    }
}
