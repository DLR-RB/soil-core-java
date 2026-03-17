package soil.transport.json;

import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.primitives.ValueType;

class JsonMessageSerializer {

    private @NotNull JsonEncoder json;

    public JsonMessageSerializer() {
        // Prepare the generator reference for the other functions
        json = new JsonEncoder();
    }

    public byte[] serialize(Message message) {
        // Begin the top-level message
        json.writeStartObject();

        writeType(message.type());
        writePath(message.path(), "path");
        writeValue(message.value(), "valueType");
        json.writeInstantProperty(message.time(), "time");
        writeSamples(message.samples());
        json.writeIntegerProperty(message.count(), "count");
        json.writeIntegerProperty(message.depth(), "depth");
        json.writeInstantProperty(message.end(), "end");
        json.writeIntegerProperty(message.id(), "id");

        // End the top-level message
        json.writeEndObject();

        // Encode the JSON result
        byte[] result = json.getBytes();
        json.reset();
        return result;
    }

    private void writeType(MessageType type) {
        if (type == MessageType.DATA) {
            // Omit data type (default)
            return;
        }
        json.writePropertyForValue("type");
        json.writeNumber(type.getCode());
    }

    /** Add path if not empty, as list of strings */
    private void writePath(Path path, String property) {
        if (path.isEmpty()) {
            return;
        }
        json.writeStringArrayProperty(path.getComponents(), property);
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
            json.writePropertyForValue(typeField);
            json.writeNumber(type.getValue());
        }

        json.writePropertyForValue("value");
        switch (value) {
            case Value.NullValue ignored -> json.writeNull();
            case Value.IntegerValue i -> json.writeNumber(i.value());
            case Value.DoubleValue d -> json.writeNumber(d.value());
            case Value.StringValue s -> json.writeString(s.value());
            case Value.DataValue data -> json.writeBinary(data.value());
            case Value.PathValue path -> json.writeStringArray(path.value().getComponents());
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
            json.writeInstantProperty(sample.timestamp(), "time");

            json.writeEndObject();
        }
        json.writeEndArray();
    }
}
