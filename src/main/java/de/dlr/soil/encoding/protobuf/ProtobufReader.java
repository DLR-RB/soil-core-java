package de.dlr.soil.encoding.protobuf;

import static de.dlr.soil.encoding.protobuf.ProtobufConstants.*;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Reads the protobuf wire format of the messages defined in soil.proto,
 * according to the decoding rules of the specification.
 * <br>
 * Fields which appear multiple times are handled as by protobuf: the last scalar value is used,
 * and messages are merged.
 * Unknown fields are ignored, which includes known fields with an unexpected wire type.
 * <br>
 * A reader covers a range of the data, which is the content of one protobuf message.
 * Nested messages are read with new readers for their range, which share the nesting counter.
 */
final class ProtobufReader {

    /** The latest timestamp with the precision of one microsecond */
    private static final Instant LATEST_TIME = Timestamp.withPrecision(Instant.MAX);

    private final byte[] data;
    private int index;
    private final int end;
    private final int[] nesting;

    ProtobufReader(byte @NotNull [] data) {
        this(data, 0, data.length, new int[1]);
    }

    private ProtobufReader(byte[] data, int start, int end, int[] nesting) {
        this.data = data;
        this.index = start;
        this.end = end;
        this.nesting = nesting;
    }

    // MARK: Messages

    @NotNull Message readMessage() throws DecodingException {
        // Scalar values are converted after reading, since only the last occurrence is used
        long type = 0;
        List<String> path = new ArrayList<>();
        Double time = null;
        Double endTime = null;
        Long count = null;
        Long depth = null;
        Long id = null;
        List<ProtobufReader> treeData = new ArrayList<>(1);

        while (hasMore()) {
            long tag = readTag();
            switch ((int) tag) {
                case MSG_TYPE << 3 | WIRE_VARINT -> type = readVarInt();
                case MSG_PATH << 3 | WIRE_LEN -> path.add(readStringField());
                case MSG_START_TIME << 3 | WIRE_FIXED64 -> time = readDouble();
                case MSG_END_TIME << 3 | WIRE_FIXED64 -> endTime = readDouble();
                case MSG_COUNT << 3 | WIRE_VARINT -> count = clamp(readVarInt());
                case MSG_DEPTH << 3 | WIRE_VARINT -> depth = clamp(readVarInt());
                case MSG_ID << 3 | WIRE_VARINT -> id = readVarInt();
                case MSG_DATA << 3 | WIRE_LEN -> treeData.add(readNested());
                default -> skip(tag);
            }
        }

        MessageType messageType = messageType(type);
        SampleTree tree = SampleTree.empty();
        // The data is only used in data messages
        if (messageType == MessageType.DATA && !treeData.isEmpty()) {
            tree = merge(treeData).readTree();
            // The last sample for each timestamp wins
            tree.removeDuplicateSamples();
        }
        return new Message(messageType, new Path(path), tree, toOptionalInstant(time), count, depth,
                toOptionalInstant(endTime), id);
    }

    // MARK: Trees

    private @NotNull SampleTree readTree() throws DecodingException {
        enterNested();
        List<Sample> samples = new ArrayList<>();
        Map<String, SampleTree> children = new LinkedHashMap<>();
        while (hasMore()) {
            long tag = readTag();
            switch ((int) tag) {
                case TREE_SAMPLES << 3 | WIRE_LEN -> samples.add(readNested().readSample());
                case TREE_CHILDREN << 3 | WIRE_LEN -> {
                    ProtobufReader entry = readNested();
                    String name = "";
                    List<ProtobufReader> child = new ArrayList<>(1);
                    while (entry.hasMore()) {
                        long entryTag = entry.readTag();
                        switch ((int) entryTag) {
                            case ENTRY_KEY << 3 | WIRE_LEN -> name = entry.readStringField();
                            case ENTRY_VALUE << 3 | WIRE_LEN -> child.add(entry.readNested());
                            default -> entry.skip(entryTag);
                        }
                    }
                    // If a name appears multiple times, then the last child is used
                    children.put(Names.normalize(name), child.isEmpty() ? SampleTree.empty() : merge(child).readTree());
                }
                default -> skip(tag);
            }
        }
        leaveNested();
        return new SampleTree(samples, children);
    }

    private @NotNull Sample readSample() throws DecodingException {
        Double time = null;
        ValueFields fields = new ValueFields();
        while (hasMore()) {
            long tag = readTag();
            if (tag == (SAMPLE_TIME << 3 | WIRE_FIXED64)) {
                time = readDouble();
            } else {
                fields.read(tag);
            }
        }
        Value value = fields.value();
        if (value == null) {
            throw new DecodingException("Sample without value");
        }
        return new Sample(value, toOptionalInstant(time));
    }

    // MARK: Values

    /**
     * Read a PbValue
     */
    @NotNull Value readValue() throws DecodingException {
        ValueFields fields = new ValueFields();
        while (hasMore()) {
            fields.read(readTag());
        }
        Value value = fields.value();
        if (value == null) {
            throw new DecodingException("Value without content");
        }
        return value;
    }

    /**
     * The fields of the value oneof of a PbValue or PbSample (the field numbers are identical).
     * <br>
     * Only the member which appears last is used. If it is a message which appears multiple times
     * without another member in between, then the occurrences are merged.
     */
    private final class ValueFields {

        /** The number of the member which is set, or 0 */
        private int member;
        private long number;
        private double floating;
        private String string;
        private byte[] bytes;
        private final List<ProtobufReader> messages = new ArrayList<>(1);

        /**
         * Read the content of a field, which is skipped if it isn't a member of the oneof.
         */
        void read(long tag) throws DecodingException {
            int field = fieldNumber(tag);
            int expectedType = switch (field) {
                case VALUE_INTEGER, VALUE_NULL -> WIRE_VARINT;
                case VALUE_DOUBLE -> WIRE_FIXED64;
                case VALUE_STRING, VALUE_DATA, VALUE_PATH, VALUE_LIST, VALUE_MAP -> WIRE_LEN;
                default -> -1;
            };
            // A field with another wire type is unknown, so it doesn't change the member
            if (wireType(tag) != expectedType) {
                skip(tag);
                return;
            }
            if (field != member && !messages.isEmpty()) {
                // A discarded message must be valid too
                value();
                messages.clear();
            }
            switch (field) {
                case VALUE_INTEGER, VALUE_NULL -> number = readVarInt();
                case VALUE_DOUBLE -> floating = readDouble();
                case VALUE_STRING -> string = readStringField();
                case VALUE_DATA -> bytes = readBytesField();
                default -> messages.add(readNested());
            }
            member = field;
        }

        /**
         * @return The value, or null if no member is set
         */
        @Nullable Value value() throws DecodingException {
            return switch (member) {
                case VALUE_INTEGER -> Value.of((number >>> 1) ^ -(number & 1));
                case VALUE_DOUBLE -> Value.of(floating);
                case VALUE_STRING -> Value.of(string);
                case VALUE_DATA -> Value.of(bytes);
                case VALUE_PATH -> Value.of(merge(messages).readPath());
                case VALUE_LIST -> Value.of(merge(messages).readList());
                case VALUE_MAP -> Value.of(merge(messages).readMap());
                case VALUE_NULL -> {
                    if (number != 0) {
                        throw new DecodingException("Invalid null value");
                    }
                    yield Value.nullValue();
                }
                default -> null;
            };
        }
    }

    /**
     * Read the content of a value without its type
     */
    @NotNull Value readValueContent(@NotNull ValueType type) throws DecodingException {
        return switch (type) {
            case NULL -> {
                if (hasMore()) {
                    throw new DecodingException("A null value has no content");
                }
                yield Value.nullValue();
            }
            case INTEGER -> {
                long z = readVarInt();
                yield Value.of((z >>> 1) ^ -(z & 1));
            }
            case DOUBLE -> Value.of(readDouble());
            case STRING -> {
                String string = decodeUtf8(data, index, end - index);
                index = end;
                yield Value.of(string);
            }
            case DATA -> {
                byte[] bytes = Arrays.copyOfRange(data, index, end);
                index = end;
                yield Value.of(bytes);
            }
            case PATH -> Value.of(readPath());
            case LIST -> Value.of(readList());
            case MAP -> Value.of(readMap());
        };
    }

    private @NotNull Path readPath() throws DecodingException {
        List<String> components = new ArrayList<>();
        while (hasMore()) {
            long tag = readTag();
            if (tag == (PATH_COMPONENTS << 3 | WIRE_LEN)) {
                components.add(readStringField());
            } else {
                skip(tag);
            }
        }
        return new Path(components);
    }

    private @NotNull List<Value> readList() throws DecodingException {
        enterNested();
        List<Value> values = new ArrayList<>();
        while (hasMore()) {
            long tag = readTag();
            if (tag == (LIST_VALUES << 3 | WIRE_LEN)) {
                values.add(readNested().readValue());
            } else {
                skip(tag);
            }
        }
        leaveNested();
        return values;
    }

    private @NotNull Map<String, Value> readMap() throws DecodingException {
        enterNested();
        Map<String, Value> values = new LinkedHashMap<>();
        while (hasMore()) {
            long tag = readTag();
            if (tag != (MAP_VALUES << 3 | WIRE_LEN)) {
                skip(tag);
                continue;
            }
            ProtobufReader entry = readNested();
            String key = "";
            List<ProtobufReader> value = new ArrayList<>(1);
            while (entry.hasMore()) {
                long entryTag = entry.readTag();
                switch ((int) entryTag) {
                    case ENTRY_KEY << 3 | WIRE_LEN -> key = entry.readStringField();
                    case ENTRY_VALUE << 3 | WIRE_LEN -> value.add(entry.readNested());
                    default -> entry.skip(entryTag);
                }
            }
            // A missing value is a PbValue without any field set
            if (value.isEmpty()) {
                throw new DecodingException("Map entry without value");
            }
            // If a key appears multiple times, then the last entry is used
            values.put(Names.normalize(key), merge(value).readValue());
        }
        leaveNested();
        return values;
    }

    // MARK: Merging

    /**
     * Merge the occurrences of a message field, which in protobuf is the same as
     * concatenating their contents.
     * @param parts The occurrences in the order of their appearance, at least one
     */
    private @NotNull ProtobufReader merge(@NotNull List<ProtobufReader> parts) throws DecodingException {
        if (parts.size() == 1) {
            return parts.getFirst();
        }
        ByteArrayOutputStream joined = new ByteArrayOutputStream();
        for (ProtobufReader part : parts) {
            // Each occurrence must be complete on its own
            part.checkFields();
            joined.write(part.data, part.index, part.end - part.index);
        }
        byte[] bytes = joined.toByteArray();
        return new ProtobufReader(bytes, 0, bytes.length, nesting);
    }

    /**
     * Ensure that the data consists of complete fields, without consuming it.
     */
    private void checkFields() throws DecodingException {
        ProtobufReader reader = new ProtobufReader(data, index, end, nesting);
        while (reader.hasMore()) {
            reader.skip(reader.readTag());
        }
    }

    // MARK: Fields

    /**
     * Ensure that all data was read.
     */
    void expectEnd() throws DecodingException {
        if (index != end) {
            throw new DecodingException("Unexpected " + (end - index) + " bytes after end of data");
        }
    }

    private boolean hasMore() {
        return index < end;
    }

    private long readTag() throws DecodingException {
        long tag = readVarInt();
        if (tag < 0 || (tag >>> 3) == 0 || (tag >>> 3) > 0x1FFFFFFFL) {
            throw new DecodingException("Invalid field tag");
        }
        return tag;
    }

    private static int fieldNumber(long tag) {
        return (int) (tag >>> 3);
    }

    private static int wireType(long tag) {
        return (int) (tag & 7);
    }

    private @NotNull String readStringField() throws DecodingException {
        int length = readLength();
        int start = index;
        index += length;
        return decodeUtf8(data, start, length);
    }

    private byte @NotNull [] readBytesField() throws DecodingException {
        int length = readLength();
        byte[] result = Arrays.copyOfRange(data, index, index + length);
        index += length;
        return result;
    }

    /**
     * Read the range of a nested message
     */
    private @NotNull ProtobufReader readNested() throws DecodingException {
        int length = readLength();
        ProtobufReader nested = new ProtobufReader(data, index, index + length, nesting);
        index += length;
        return nested;
    }

    private int readLength() throws DecodingException {
        long length = readVarInt();
        if (length < 0 || length > end - index) {
            throw new DecodingException("Length " + Long.toUnsignedString(length) + " exceeds the remaining "
                    + (end - index) + " bytes");
        }
        return (int) length;
    }

    private void skip(long tag) throws DecodingException {
        switch (wireType(tag)) {
            case WIRE_VARINT -> readVarInt();
            case WIRE_FIXED64 -> skipBytes(8);
            case WIRE_LEN -> skipBytes(readLength());
            case WIRE_FIXED32 -> skipBytes(4);
            case WIRE_START_GROUP -> skipGroup(fieldNumber(tag));
            default -> throw new DecodingException("Unsupported wire type " + wireType(tag));
        }
    }

    /**
     * Skip the fields of a group, which ends with the end tag of the same field.
     * Groups are deprecated, and not used by SOIL, but protobuf accepts them as unknown fields.
     */
    private void skipGroup(int field) throws DecodingException {
        enterNested();
        long tag = readTag();
        while (wireType(tag) != WIRE_END_GROUP) {
            skip(tag);
            tag = readTag();
        }
        if (fieldNumber(tag) != field) {
            throw new DecodingException("Group of field " + field + " ends with field " + fieldNumber(tag));
        }
        leaveNested();
    }

    private void skipBytes(int count) throws DecodingException {
        if (count > end - index) {
            throw new DecodingException("Data ended prematurely");
        }
        index += count;
    }

    private double readDouble() throws DecodingException {
        if (end - index < 8) {
            throw new DecodingException("Data ended prematurely");
        }
        long bits = 0;
        for (int i = 7; i >= 0; i--) {
            bits = (bits << 8) | (data[index + i] & 0xFF);
        }
        index += 8;
        return Double.longBitsToDouble(bits);
    }

    /**
     * Read a VarInt (at most 10 bytes), returning the 64-bit pattern
     */
    private long readVarInt() throws DecodingException {
        long value = 0;
        for (int shift = 0; shift < 70; shift += 7) {
            if (index >= end) {
                throw new DecodingException("Data ended prematurely");
            }
            int b = data[index++] & 0xFF;
            value |= ((long) (b & 0x7F)) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
        throw new DecodingException("VarInt too long");
    }

    // MARK: Conversions

    /**
     * Counts and depths are unsigned, and clamped to the range of a signed long
     */
    private static long clamp(long unsigned) {
        return unsigned < 0 ? Long.MAX_VALUE : unsigned;
    }

    private static @Nullable Instant toOptionalInstant(@Nullable Double seconds) throws DecodingException {
        return seconds == null ? null : toInstant(seconds);
    }

    private static @NotNull Instant toInstant(double seconds) throws DecodingException {
        if (!Double.isFinite(seconds)) {
            throw new DecodingException("Non-finite timestamp");
        }
        try {
            return Timestamp.fromUnix(seconds);
        } catch (DateTimeException e) {
            // Clamp to the range of Instant
            return seconds < 0 ? Instant.MIN : LATEST_TIME;
        }
    }

    private static @NotNull String decodeUtf8(byte[] data, int start, int length) throws DecodingException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data, start, length))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new DecodingException("Invalid UTF-8 string", e);
        }
    }

    private void enterNested() throws DecodingException {
        nesting[0]++;
        if (nesting[0] > MAX_NESTING) {
            throw new DecodingException("Nesting too deep");
        }
    }

    private void leaveNested() {
        nesting[0]--;
    }
}
