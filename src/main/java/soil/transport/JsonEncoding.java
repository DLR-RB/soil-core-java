package soil.transport;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import soil.primitives.Message;

import java.io.IOException;

import org.jetbrains.annotations.NotNull;

/**
 * JSON implementation of the MessageEncoding interface.
 *
 * Converts Message objects to and from JSON.
 */
public class JsonEncoding implements MessageEncoding {

    private final JsonMapper mapper;

    public JsonEncoding() {

        // Register custom message serializer/deserializer
        SimpleModule module = new SimpleModule();
        module.addSerializer(Message.class, new SoilMessageSerializer());
        module.addDeserializer(Message.class, new SoilMessageDeserializer());

        // Build the mapper with the module
        mapper = JsonMapper.builder()
        .addModule(module)
        .build();
    }

    @Override
    public @NotNull byte[] encode(@NotNull Message message) throws IOException {
        if (message == null) {
            throw new NullPointerException("No message provided to JSON encoding");
        }
        try {
            return mapper.writeValueAsBytes(message);
        } catch (JacksonException e) {
            throw new IOException("Failed to encode message to JSON", e);
        }
    }

    @Override
    public @NotNull Message decode(@NotNull byte[] data) throws IOException {
        if (data == null) {
            throw new NullPointerException("No data provided to JSON decoding");
        }
        try {
            return mapper.readValue(data, Message.class);
        } catch (JacksonException e) {
            throw new IOException("Failed to decode message from JSON", e);
        }
    }
}
