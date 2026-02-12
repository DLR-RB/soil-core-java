package soil.transport;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import soil.primitives.Message;

import java.io.IOException;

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
    public byte[] encode(Message message) throws IOException {
        try {
            return mapper.writeValueAsBytes(message);
        } catch (JacksonException e) {
            throw new IOException("Failed to encode message to JSON", e);
        }
    }

    @Override
    public Message decode(byte[] data) throws IOException {
        try {
            return mapper.readValue(data, Message.class);
        } catch (JacksonException e) {
            throw new IOException("Failed to decode message from JSON", e);
        }
    }
}
