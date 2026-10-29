package soil.encoding.json;

import soil.encoding.MessageEncoding;
import soil.messaging.Message;

import org.jetbrains.annotations.NotNull;

/**
 * JSON implementation of the MessageEncoding interface.
 * <br>
 * Converts Message objects to and from JSON, in a compact format.
 * The JSON layout is largely the same as for the "standard" JsonEncoding,
 * but with field names of only one character.
 * Additionally, message and value types are encoded as integers instead of strings.
 */
public class CompactJsonEncoding implements MessageEncoding {

    private final CompactJsonKeyConverter converter;

    /**
     * Create an object that can perform json encoding.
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
    public @NotNull Message decode(byte @NotNull [] data) throws IllegalArgumentException {
        if (data == null) {
            throw new IllegalArgumentException("No data provided to JSON decoding");
        }
        return new GenericJsonDeserializer(data, converter).deserialize();
    }
}
