package de.dlr.soil.encoding.binary;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Names;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

/**
 * Reads messages and values in the binary encoding, according to the decoding rules of the specification.
 */
final class BinaryReader {

    private final byte[] data;
    private int index = 0;
    private int nesting = 0;

    BinaryReader(byte @NotNull [] data) {
        this.data = data;
    }

    /**
     * Ensure that all data was read.
     * @throws DecodingException if additional bytes follow
     */
    void expectEnd() throws DecodingException {
        if (index != data.length) {
            throw new DecodingException("Unexpected " + (data.length - index) + " bytes after end of data");
        }
    }

    // MARK: Messages

    @NotNull Message readMessage() throws DecodingException {
        int header = readByte();
        MessageType type = BinaryConstants.messageType(header >>> 5);
        Long id = (header & BinaryConstants.HAS_ID) != 0 ? readVarInt() : null;
        Long count = (header & BinaryConstants.HAS_COUNT) != 0 ? readUnsigned() : null;
        Long depth = (header & BinaryConstants.HAS_DEPTH) != 0 ? readUnsigned() : null;
        Instant time = (header & BinaryConstants.HAS_TIME) != 0 ? readTimestamp() : null;
        Instant end = (header & BinaryConstants.HAS_END) != 0 ? readTimestamp() : null;
        Path path = readPath();
        SampleTree tree = type == MessageType.DATA ? readTree() : SampleTree.empty();
        expectEnd();
        // The last sample for each timestamp wins
        tree.removeDuplicateSamples();
        return new Message(type, path, tree, time, count, depth, end, id);
    }

    private @NotNull SampleTree readTree() throws DecodingException {
        enterNested();
        int header = readByte();
        long childCount = header >>> 4;
        long sampleCount = header & 0x0F;
        if (childCount == 15) childCount = readCount();
        if (sampleCount == 15) sampleCount = readCount();
        checkCount(childCount);
        checkCount(sampleCount);

        List<Sample> samples = new ArrayList<>((int) sampleCount);
        for (long i = 0; i < sampleCount; i++) {
            samples.add(readSample());
        }
        Map<String, SampleTree> children = childCount == 0 ? Map.of() : new HashMap<>();
        for (long i = 0; i < childCount; i++) {
            String name = readString();
            // If a name appears multiple times, then the last child is used
            children.put(Names.normalize(name), readTree());
        }
        leaveNested();
        return new SampleTree(samples, children);
    }

    private @NotNull Sample readSample() throws DecodingException {
        int header = readByte();
        ValueType type = BinaryConstants.valueType(header & 0x7F);
        Instant timestamp = (header & BinaryConstants.HAS_TIMESTAMP) != 0 ? readTimestamp() : null;
        return new Sample(readValueContent(type), timestamp);
    }

    // MARK: Values

    @NotNull Value readTaggedValue() throws DecodingException {
        ValueType type = BinaryConstants.valueType(readByte());
        return readValueContent(type);
    }

    @NotNull Value readValueContent(@NotNull ValueType type) throws DecodingException {
        return switch (type) {
            case NULL -> Value.nullValue();
            case INTEGER -> Value.of(readZigZag());
            case DOUBLE -> Value.of(readDouble());
            case STRING -> Value.of(readString());
            case DATA -> Value.of(readBytes(readCount()));
            case PATH -> Value.of(readPath());
            case LIST -> {
                enterNested();
                long count = readCount();
                checkCount(count);
                List<Value> list = new ArrayList<>((int) count);
                for (long i = 0; i < count; i++) {
                    list.add(readTaggedValue());
                }
                leaveNested();
                yield Value.of(list);
            }
            case MAP -> {
                enterNested();
                long count = readCount();
                checkCount(count);
                Map<String, Value> map = new LinkedHashMap<>();
                for (long i = 0; i < count; i++) {
                    String key = readString();
                    // If a key appears multiple times, then the last entry is used
                    map.put(Names.normalize(key), readTaggedValue());
                }
                leaveNested();
                yield Value.of(map);
            }
        };
    }

    // MARK: Primitives

    private @NotNull Path readPath() throws DecodingException {
        long count = readCount();
        checkCount(count);
        List<String> components = new ArrayList<>((int) count);
        for (long i = 0; i < count; i++) {
            components.add(readString());
        }
        return new Path(components);
    }

    private @NotNull String readString() throws DecodingException {
        // Invalid UTF-8 sequences are replaced with U+FFFD
        return new String(readBytes(readCount()), StandardCharsets.UTF_8);
    }

    private byte @NotNull [] readBytes(long count) throws DecodingException {
        checkCount(count);
        byte[] result = new byte[(int) count];
        System.arraycopy(data, index, result, 0, (int) count);
        index += (int) count;
        return result;
    }

    private @NotNull Instant readTimestamp() throws DecodingException {
        double seconds = readDouble();
        if (!Double.isFinite(seconds)) {
            throw new DecodingException("Non-finite timestamp");
        }
        try {
            return Timestamp.fromUnix(seconds);
        } catch (DateTimeException e) {
            throw new DecodingException("Timestamp out of range: " + seconds, e);
        }
    }

    private double readDouble() throws DecodingException {
        long bits = 0;
        for (int i = 0; i < 8; i++) {
            bits = (bits << 8) | readByte();
        }
        return Double.longBitsToDouble(bits);
    }

    private long readZigZag() throws DecodingException {
        long z = readVarInt();
        return (z >>> 1) ^ -(z & 1);
    }

    /**
     * Read an unsigned VarInt, clamped to the range of a signed long.
     */
    private long readUnsigned() throws DecodingException {
        long value = readVarInt();
        return value < 0 ? Long.MAX_VALUE : value;
    }

    /**
     * Read a count of elements. Counts can never be larger than the remaining bytes,
     * so values that don't fit into a signed long are invalid in any case.
     */
    private long readCount() throws DecodingException {
        long value = readVarInt();
        if (value < 0) {
            throw new DecodingException("Count too large");
        }
        return value;
    }

    /**
     * Read a VarInt (at most 9 bytes), returning the 64-bit pattern of the unsigned value.
     */
    private long readVarInt() throws DecodingException {
        long value = 0;
        for (int shift = 0; shift < 56; shift += 7) {
            int b = readByte();
            value |= ((long) (b & 0x7F)) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
        return value | (((long) readByte()) << 56);
    }

    private int readByte() throws DecodingException {
        if (index >= data.length) {
            throw new DecodingException("Data ended prematurely");
        }
        return data[index++] & 0xFF;
    }

    private void checkCount(long count) throws DecodingException {
        if (count > data.length - index) {
            throw new DecodingException("Count " + count + " exceeds the remaining " + (data.length - index) + " bytes");
        }
    }

    private void enterNested() throws DecodingException {
        nesting++;
        if (nesting > BinaryConstants.MAX_NESTING) {
            throw new DecodingException("Nesting too deep");
        }
    }

    private void leaveNested() {
        nesting--;
    }
}
