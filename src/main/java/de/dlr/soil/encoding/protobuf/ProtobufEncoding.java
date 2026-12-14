package de.dlr.soil.encoding.protobuf;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.ValueEncoding;
import de.dlr.soil.messaging.Message;

/**
 * The protobuf encoding of SOIL messages and values (see Docs/Encodings/protobuf/Protobuf.md).
 * <br>
 * The encoding is deterministic: fields are written in the order of their numbers,
 * and children and map entries are sorted by name.
 * Decoding errors are reported as {@link DecodingException}.
 */
public class ProtobufEncoding implements MessageEncoding, ValueEncoding {

    /**
     * Create a protobuf encoding
     */
    public ProtobufEncoding() {
    }

    @Override
    public byte @NotNull [] encode(@NotNull Message message) {
        ProtobufWriter writer = new ProtobufWriter();
        writer.writeMessage(message);
        return writer.bytes();
    }

    @Override
    public @NotNull Message decode(byte @NotNull [] data) throws DecodingException {
        return new ProtobufReader(data).readMessage();
    }

    // MARK: ValueEncoding

    @Override
    public byte @NotNull [] encodeValue(@NotNull Value value) {
        return ProtobufWriter.taggedValueBytes(value);
    }

    @Override
    public @NotNull Value decodeValue(byte @NotNull [] data) throws DecodingException {
        return new ProtobufReader(data).readValue();
    }

    @Override
    public byte @NotNull [] encodeValueContent(@NotNull Value value) {
        return ProtobufWriter.valueContentBytes(value);
    }

    @Override
    public @NotNull Value decodeValueContent(byte @NotNull [] data, @NotNull ValueType type) throws DecodingException {
        ProtobufReader reader = new ProtobufReader(data);
        Value value = reader.readValueContent(type);
        reader.expectEnd();
        return value;
    }
}
