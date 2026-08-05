package soil.encoding.json;

import soil.encoding.MessageEncoding;
import soil.messaging.Message;

import java.io.IOException;

import org.jetbrains.annotations.NotNull;

/**
 * JSON implementation of the MessageEncoding interface.
 * <br>
 * Converts Message objects to and from JSON.
 */
public class JsonEncoding implements MessageEncoding {

    /**
     * Create an object that can perform json encoding.
     */
    public JsonEncoding() { }

    @Override
    public byte @NotNull [] encode(@NotNull Message message) throws IllegalArgumentException {
        if (message == null) {
            throw new IllegalArgumentException("No message provided to JSON encoding");
        }
        return new JsonMessageSerializer().serialize(message);
    }

    @Override
    public @NotNull Message decode(byte @NotNull [] data) throws IllegalArgumentException {
        if (data == null) {
            throw new IllegalArgumentException("No data provided to JSON decoding");
        }
        return new JsonMessageDeserializer(data).deserialize();
    }
}
