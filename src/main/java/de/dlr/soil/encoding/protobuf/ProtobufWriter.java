package de.dlr.soil.encoding.protobuf;

import static de.dlr.soil.encoding.protobuf.ProtobufConstants.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

/**
 * Writes the protobuf wire format of the messages defined in soil.proto.
 * <br>
 * The output is deterministic: fields are written in the order of their numbers,
 * and children and map entries are sorted by name.
 */
final class ProtobufWriter {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    byte @NotNull [] bytes() {
        return out.toByteArray();
    }

    // MARK: Messages

    void writeMessage(@NotNull Message message) {
        MessageType type = message.type();
        // The default value of an enum is not written
        if (type != MessageType.DATA) {
            writeTag(MSG_TYPE, WIRE_VARINT);
            writeVarInt(messageTypeNumber(type));
        }
        for (String component : message.path().getComponents()) {
            writeStringField(MSG_PATH, component);
        }
        writeOptionalTimestamp(MSG_START_TIME, message.time());
        writeOptionalTimestamp(MSG_END_TIME, message.end());
        writeOptionalUnsigned(MSG_COUNT, message.count());
        writeOptionalUnsigned(MSG_DEPTH, message.depth());
        if (message.id() != null) {
            writeTag(MSG_ID, WIRE_VARINT);
            writeVarInt(message.id());
        }
        // The tree is only used in data messages
        if (type == MessageType.DATA) {
            SampleTree tree = message.tree();
            if (!tree.samples().isEmpty() || !tree.children.isEmpty()) {
                writeMessageField(MSG_DATA, treeBytes(tree));
            }
        }
    }

    private void writeOptionalTimestamp(int field, @Nullable Instant time) {
        if (time != null) {
            writeTag(field, WIRE_FIXED64);
            writeDouble(toSeconds(time));
        }
    }

    /**
     * Counts and depths are unsigned, so negative values are encoded as 0
     */
    private void writeOptionalUnsigned(int field, @Nullable Long value) {
        if (value != null) {
            writeTag(field, WIRE_VARINT);
            writeVarInt(Math.max(value, 0));
        }
    }

    static double toSeconds(@NotNull Instant time) {
        return ((double) time.getEpochSecond()) + ((double) time.getNano()) / 1e9;
    }

    // MARK: Trees

    private static byte @NotNull [] treeBytes(@NotNull SampleTree tree) {
        ProtobufWriter writer = new ProtobufWriter();
        for (Sample sample : tree.samples()) {
            writer.writeMessageField(TREE_SAMPLES, sampleBytes(sample));
        }
        List<Map.Entry<String, SampleTree>> children = new ArrayList<>(tree.children.entrySet());
        children.sort((a, b) -> compareUtf8(a.getKey(), b.getKey()));
        for (Map.Entry<String, SampleTree> child : children) {
            ProtobufWriter entry = new ProtobufWriter();
            entry.writeStringField(ENTRY_KEY, child.getKey());
            entry.writeMessageField(ENTRY_VALUE, treeBytes(child.getValue()));
            writer.writeMessageField(TREE_CHILDREN, entry.bytes());
        }
        return writer.bytes();
    }

    private static byte @NotNull [] sampleBytes(@NotNull Sample sample) {
        ProtobufWriter writer = new ProtobufWriter();
        writer.writeOptionalTimestamp(SAMPLE_TIME, sample.timestamp());
        writer.writeValueField(sample.value());
        return writer.bytes();
    }

    // MARK: Values

    /**
     * Write a value as a field of a PbValue or PbSample (the field numbers are identical)
     */
    void writeValueField(@NotNull Value value) {
        int field = valueField(value.getValueType());
        switch (value) {
            case Value.NullValue ignored -> {
                writeTag(field, WIRE_VARINT);
                writeVarInt(0);
            }
            case Value.IntegerValue v -> {
                writeTag(field, WIRE_VARINT);
                writeVarInt((v.value() << 1) ^ (v.value() >> 63));
            }
            case Value.DoubleValue v -> {
                writeTag(field, WIRE_FIXED64);
                writeDouble(v.value());
            }
            case Value.StringValue v -> writeStringField(field, v.value());
            case Value.DataValue v -> writeMessageField(field, v.value());
            case Value.PathValue v -> writeMessageField(field, pathBytes(v.value()));
            case Value.ListValue v -> writeMessageField(field, listBytes(v));
            case Value.MapValue v -> writeMessageField(field, mapBytes(v));
        }
    }

    /**
     * The serialized PbValue
     */
    static byte @NotNull [] taggedValueBytes(@NotNull Value value) {
        ProtobufWriter writer = new ProtobufWriter();
        writer.writeValueField(value);
        return writer.bytes();
    }

    /**
     * The payload of a value without field tag and length prefix
     */
    static byte @NotNull [] valueContentBytes(@NotNull Value value) {
        ProtobufWriter writer = new ProtobufWriter();
        switch (value) {
            case Value.NullValue ignored -> { }
            case Value.IntegerValue v -> writer.writeVarInt((v.value() << 1) ^ (v.value() >> 63));
            case Value.DoubleValue v -> writer.writeDouble(v.value());
            case Value.StringValue v -> writer.out.writeBytes(v.value().getBytes(StandardCharsets.UTF_8));
            case Value.DataValue v -> writer.out.writeBytes(v.value());
            case Value.PathValue v -> writer.out.writeBytes(pathBytes(v.value()));
            case Value.ListValue v -> writer.out.writeBytes(listBytes(v));
            case Value.MapValue v -> writer.out.writeBytes(mapBytes(v));
        }
        return writer.bytes();
    }

    private static byte @NotNull [] pathBytes(@NotNull Path path) {
        ProtobufWriter writer = new ProtobufWriter();
        for (String component : path.getComponents()) {
            writer.writeStringField(PATH_COMPONENTS, component);
        }
        return writer.bytes();
    }

    private static byte @NotNull [] listBytes(@NotNull Value.ListValue list) {
        ProtobufWriter writer = new ProtobufWriter();
        for (Value element : list.value()) {
            writer.writeMessageField(LIST_VALUES, taggedValueBytes(element));
        }
        return writer.bytes();
    }

    private static byte @NotNull [] mapBytes(@NotNull Value.MapValue map) {
        ProtobufWriter writer = new ProtobufWriter();
        List<Map.Entry<String, Value>> entries = new ArrayList<>(map.value().entrySet());
        entries.sort((a, b) -> compareUtf8(a.getKey(), b.getKey()));
        for (Map.Entry<String, Value> e : entries) {
            ProtobufWriter entry = new ProtobufWriter();
            entry.writeStringField(ENTRY_KEY, e.getKey());
            entry.writeMessageField(ENTRY_VALUE, taggedValueBytes(e.getValue()));
            writer.writeMessageField(MAP_VALUES, entry.bytes());
        }
        return writer.bytes();
    }

    // MARK: Primitives

    private void writeStringField(int field, @NotNull String value) {
        writeMessageField(field, value.getBytes(StandardCharsets.UTF_8));
    }

    /** Write a length-delimited field */
    private void writeMessageField(int field, byte @NotNull [] content) {
        writeTag(field, WIRE_LEN);
        writeVarInt(content.length);
        out.writeBytes(content);
    }

    private void writeTag(int field, int wireType) {
        writeVarInt(((long) field << 3) | wireType);
    }

    private void writeDouble(double value) {
        long bits = Double.doubleToRawLongBits(value);
        for (int shift = 0; shift < 64; shift += 8) {
            out.write((int) (bits >>> shift) & 0xFF);
        }
    }

    private void writeVarInt(long value) {
        while ((value & ~0x7FL) != 0) {
            out.write((int) ((value & 0x7F) | 0x80));
            value >>>= 7;
        }
        out.write((int) value);
    }

    /**
     * Compare strings by their UTF-8 bytes (equivalent to comparing code points).
     */
    private static int compareUtf8(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i);
            int cb = b.codePointAt(j);
            if (ca != cb) {
                return Integer.compare(ca, cb);
            }
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }
}
