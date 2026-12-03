package de.dlr.soil.encoding.json;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.ValueEncoding;
import de.dlr.soil.messaging.Message;

/**
 * The compact JSON encoding of SOIL messages and values (see Docs/Encodings/Compact JSON.md).
 * <br>
 * The JSON layout is the same as for the standard {@link JsonEncoding},
 * but with field names of only one character, and integer codes for message and value types.
 * Decoding errors are reported as {@link DecodingException}.
 */
public class CompactJsonEncoding implements MessageEncoding, ValueEncoding {

    private final @NotNull CompactJsonKeyConverter converter;

    /**
     * Create a new encoding instance
     */
    public CompactJsonEncoding() {
        converter = new CompactJsonKeyConverter();
    }

    @Override
    public byte @NotNull [] encode(@NotNull Message message) throws IllegalArgumentException {
        if (message == null) {
            throw new IllegalArgumentException("No message provided to JSON encoding");
        }
        return new GenericJsonSerializer(converter).serialize(message);
    }

    @Override
    public @NotNull Message decode(byte @NotNull [] data) throws DecodingException {
        if (data == null) {
            throw new DecodingException("No data provided to JSON decoding");
        }
        return new GenericJsonDeserializer(converter).deserialize(data);
    }

    // MARK: ValueEncoding

    @Override
    public byte @NotNull [] encodeValue(@NotNull Value value) {
        return new GenericJsonSerializer(converter).serializeTaggedValue(value);
    }

    @Override
    public @NotNull Value decodeValue(byte @NotNull [] data) throws DecodingException {
        return new GenericJsonDeserializer(converter).deserializeTaggedValue(data);
    }

    @Override
    public byte @NotNull [] encodeValueContent(@NotNull Value value) {
        return new GenericJsonSerializer(converter).serializeValueContent(value);
    }

    @Override
    public @NotNull Value decodeValueContent(byte @NotNull [] data, @NotNull ValueType type) throws DecodingException {
        return new GenericJsonDeserializer(converter).deserializeValueContent(data, type);
    }
}
