package de.dlr.soil.encoding.binary;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

/**
 * Writes messages and values in the binary encoding.
 */
final class BinaryWriter {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream(64);

    byte[] bytes() {
        return out.toByteArray();
    }

    // MARK: Messages

    void writeMessage(@NotNull Message message) {
        Long id = message.id();
        Long count = message.count();
        Long depth = message.depth();
        Instant time = message.time();
        Instant end = message.end();

        int header = BinaryConstants.messageTypeCode(message.type()) << 5;
        if (id != null) header |= BinaryConstants.HAS_ID;
        if (count != null) header |= BinaryConstants.HAS_COUNT;
        if (depth != null) header |= BinaryConstants.HAS_DEPTH;
        if (time != null) header |= BinaryConstants.HAS_TIME;
        if (end != null) header |= BinaryConstants.HAS_END;
        out.write(header);

        if (id != null) writeVarInt(id);
        // Counts and depths are unsigned, negative values are encoded as zero
        if (count != null) writeVarInt(Math.max(0, count));
        if (depth != null) writeVarInt(Math.max(0, depth));
        if (time != null) writeTimestamp(time);
        if (end != null) writeTimestamp(end);
        writePath(message.path());

        if (message.type() == MessageType.DATA) {
            writeTree(message.tree());
        }
    }

    private void writeTree(@NotNull SampleTree tree) {
        List<Sample> samples = tree.samples();
        // Children are sorted by name for a deterministic encoding
        List<Map.Entry<String, SampleTree>> children = new ArrayList<>(tree.children.entrySet());
        children.sort(Map.Entry.comparingByKey(BinaryWriter::compareUtf8));

        int childNibble = Math.min(children.size(), 15);
        int sampleNibble = Math.min(samples.size(), 15);
        out.write((childNibble << 4) | sampleNibble);
        if (childNibble == 15) writeVarInt(children.size());
        if (sampleNibble == 15) writeVarInt(samples.size());

        for (Sample sample : samples) {
            writeSample(sample);
        }
        for (Map.Entry<String, SampleTree> child : children) {
            writeString(child.getKey());
            writeTree(child.getValue());
        }
    }

    private void writeSample(@NotNull Sample sample) {
        Instant timestamp = sample.timestamp();
        int header = BinaryConstants.valueTypeCode(sample.value().getValueType());
        if (timestamp != null) {
            header |= BinaryConstants.HAS_TIMESTAMP;
        }
        out.write(header);
        if (timestamp != null) {
            writeTimestamp(timestamp);
        }
        writeValueContent(sample.value());
    }

    // MARK: Values

    void writeTaggedValue(@NotNull Value value) {
        out.write(BinaryConstants.valueTypeCode(value.getValueType()));
        writeValueContent(value);
    }

    void writeValueContent(@NotNull Value value) {
        switch (value) {
            case Value.NullValue ignored -> { }
            case Value.IntegerValue i -> writeZigZag(i.value());
            case Value.DoubleValue d -> writeDouble(d.value());
            case Value.StringValue s -> writeString(s.value());
            case Value.DataValue data -> {
                writeVarInt(data.value().length);
                out.writeBytes(data.value());
            }
            case Value.PathValue p -> writePath(p.value());
            case Value.ListValue list -> {
                writeVarInt(list.value().size());
                for (Value element : list.value()) {
                    writeTaggedValue(element);
                }
            }
            case Value.MapValue map -> {
                // Entries are sorted by key for a deterministic encoding
                List<Map.Entry<String, Value>> entries = new ArrayList<>(map.value().entrySet());
                entries.sort(Map.Entry.comparingByKey(BinaryWriter::compareUtf8));
                writeVarInt(entries.size());
                for (Map.Entry<String, Value> entry : entries) {
                    writeString(entry.getKey());
                    writeTaggedValue(entry.getValue());
                }
            }
        }
    }

    // MARK: Primitives

    private void writePath(@NotNull Path path) {
        List<String> components = path.getComponents();
        writeVarInt(components.size());
        for (String component : components) {
            writeString(component);
        }
    }

    private void writeString(@NotNull String value) {
        byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(utf8.length);
        out.writeBytes(utf8);
    }

    private void writeTimestamp(@NotNull Instant time) {
        double seconds = ((double) time.getEpochSecond()) + ((double) time.getNano()) / 1e9;
        writeDouble(seconds);
    }

    private void writeDouble(double value) {
        long bits = Double.doubleToRawLongBits(value);
        for (int shift = 56; shift >= 0; shift -= 8) {
            out.write((int) (bits >>> shift) & 0xFF);
        }
    }

    private void writeZigZag(long value) {
        writeVarInt((value << 1) ^ (value >> 63));
    }

    /**
     * Write an unsigned 64-bit VarInt (at most 9 bytes).
     */
    void writeVarInt(long value) {
        for (int i = 0; i < 8; i++) {
            if ((value & ~0x7FL) == 0) {
                out.write((int) value);
                return;
            }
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
