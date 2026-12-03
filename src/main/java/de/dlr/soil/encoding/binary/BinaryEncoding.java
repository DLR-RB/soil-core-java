package de.dlr.soil.encoding.binary;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.ValueEncoding;
import de.dlr.soil.messaging.Message;

/**
 * The binary encoding of SOIL messages and values (see Docs/Encodings/Binary.md).
 * <br>
 * The encoding is deterministic: children and map entries are sorted by name,
 * and VarInts use the shortest representation. Samples are written in the order of the tree.
 * Decoding errors are reported as {@link DecodingException}.
 */
public class BinaryEncoding implements MessageEncoding, ValueEncoding {

    /**
     * Create a binary encoding
     */
    public BinaryEncoding() {
    }

    @Override
    public byte @NotNull [] encode(@NotNull Message message) {
        BinaryWriter writer = new BinaryWriter();
        writer.writeMessage(message);
        return writer.bytes();
    }

    @Override
    public @NotNull Message decode(byte @NotNull [] data) throws DecodingException {
        return new BinaryReader(data).readMessage();
    }

    // MARK: ValueEncoding

    @Override
    public byte @NotNull [] encodeValue(@NotNull Value value) {
        BinaryWriter writer = new BinaryWriter();
        writer.writeTaggedValue(value);
        return writer.bytes();
    }

    @Override
    public @NotNull Value decodeValue(byte @NotNull [] data) throws DecodingException {
        BinaryReader reader = new BinaryReader(data);
        Value value = reader.readTaggedValue();
        reader.expectEnd();
        return value;
    }

    @Override
    public byte @NotNull [] encodeValueContent(@NotNull Value value) {
        BinaryWriter writer = new BinaryWriter();
        writer.writeValueContent(value);
        return writer.bytes();
    }

    @Override
    public @NotNull Value decodeValueContent(byte @NotNull [] data, @NotNull ValueType type) throws DecodingException {
        BinaryReader reader = new BinaryReader(data);
        Value value = reader.readValueContent(type);
        reader.expectEnd();
        return value;
    }
}
