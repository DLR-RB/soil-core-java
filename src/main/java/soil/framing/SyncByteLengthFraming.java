package soil.framing;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.NotNull;

import soil.utils.ByteRingBuffer;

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
    public byte @NotNull [] encodeForStream(byte @NotNull [] message) {

        if (message.length > maxPayloadLength) {
            throw new RuntimeException("Payload too large"); // map to FramingError.payloadTooLarge
        }

        byte[] lengthBytes = new byte[]{
            (byte) ((message.length >> 8) & 0xFF),
            (byte) (message.length & 0xFF)
        };

        byte[] framed = new byte[syncBytes.length + 2 + message.length];
        System.arraycopy(syncBytes, 0, framed, 0, syncBytes.length);
        System.arraycopy(lengthBytes, 0, framed, syncBytes.length, 2);
        System.arraycopy(message, 0, framed, syncBytes.length + 2, message.length);

        return framed;
    }

    @Override
    public @NotNull List<byte @NotNull []> processStreamBytes(byte @NotNull [] data) {
        ring.add(data);

        List<byte[]> messages = new ArrayList<>();

        while (true) {
            if (ring.available() < headerSize) break;

            int syncOffset = ring.findSequence(syncBytes);
            if (syncOffset < 0) {
                ring.clear();
                break;
            }

            if (syncOffset > 0) {
                ring.discard(syncOffset);
            }

            if (ring.available() < headerSize) {
                break;
            }

            int msb = ring.peek(syncBytes.length) & 0xFF;
            int lsb = ring.peek(syncBytes.length + 1) & 0xFF;
            int length = (msb << 8) | lsb;

            if (length > maxPayloadLength) {
                ring.discard(1);
                continue;
            }

            if (ring.available() < headerSize + length) break;

            ring.discard(headerSize);
            byte[] payload = ring.readBytes(length);
            messages.add(payload);
        }

        return messages;
    }
}
