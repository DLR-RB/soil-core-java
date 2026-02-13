package soil.transport;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

import java.time.Instant;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.primitives.ValueType;

public class SoilMessageSerializer extends StdSerializer<Message> {

    private @Nullable JsonGenerator json;

    public SoilMessageSerializer() {
        super(Message.class);
    }

    @Override
    public void serialize(Message message, JsonGenerator gen, SerializationContext ctx) throws JacksonException {
        // Prepare the generator reference for the other functions
        json = gen;

        // Begin the top-level message
        json.writeStartObject();

        writeType(message.type());
        writePath(message.path(), "path");
        writeValue(message.value(), "valueType");
        writeInstant(message.time(), "time");
        writeSamples(message.samples());
        writeInteger(message.count(), "count");
        writeInteger(message.depth(), "depth");
        writeInstant(message.end(), "end");
        writeInteger(message.id(), "id");

        // End the top-level message
        json.writeEndObject();

        // Remove the generator reference
        json = null;
    }

    private void writeType(MessageType type) {
        if (type == MessageType.DATA) {
            // Omit data type (default)
            return;
        }
        json.writeNumberProperty("type", type.getCode());
    }

    /** Add path if not empty, as list of strings */
    private void writePath(Path path, String property) {
        if (path.isEmpty()) {
            return;
        }
        json.writeArrayPropertyStart(property);
        for (String s : path.getComponents()) {
            json.writeString(s);
        }
        json.writeEndArray();
    }

    /** Add the value if not null, as an array with the type */
    private void writeValue(@Nullable Value value, String typeField) {
        if (value == null) {
            return;
        }

        ValueType type = value.getValueType();
        if (type == ValueType.DATA || type == ValueType.INTEGER) {
            // We only need to add the value type for integers and data,
            // to distinguish them from doubles and strings
            // All other types can be identified from the JSON representation without an explicit type.
            json.writeNumberProperty(typeField, type.getValue());
        }

        switch (value) {
            case Value.NullValue ignored -> json.writeNullProperty("value");
            case Value.IntegerValue i -> json.writeNumberProperty("value", i.value());
            case Value.DoubleValue d -> json.writeNumberProperty("value", d.value());
            case Value.StringValue s -> json.writeStringProperty("value", s.value());
            case Value.DataValue data -> json.writeBinaryProperty("value", data.value());
            case Value.PathValue path -> writePath(path.value(), "value");
        }
    }

    private void writeSamples(List<Sample> samples) {
        if (samples.isEmpty()) {
            return;
        }
        json.writeArrayPropertyStart("samples");
        for (Sample sample : samples) {
            json.writeStartObject();

            writeValue(sample.value(), "type");
            writeInstant(sample.timestamp(), "time");

            json.writeEndObject();
        }
        json.writeEndArray();
    }

    private void writeInteger(@Nullable Long value, String property) {
        if (value == null) {
            return;
        }
        json.writeNumberProperty(property, value.intValue());
    }

    private void writeInstant(Instant time, String property) {
        if (time == null) {
            return;
        }
        double value = ((double) time.getEpochSecond()) + ((double) time.getNano()) / 1e9;
        json.writeNumberProperty(property, value);
    }
}
