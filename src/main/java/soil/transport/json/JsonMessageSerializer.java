package soil.transport.json;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;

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
        json.writeIntegerProperty(message.count(), "count");
        json.writeIntegerProperty(message.depth(), "depth");
        json.writeInstantProperty(message.end(), "end");
        json.writeIntegerProperty(message.id(), "id");
        Instant time = message.time();
        writeTreeContent(message.tree(), time == null);
        json.writeInstantProperty(time, "time");

        // End the top-level message
        json.writeEndObject();

        // Encode the JSON result
        byte[] result = json.getBytes();
        json.reset();
        return result;
    }

    private void writeChildren(Map<String, SampleTree> children) {
        if (children.isEmpty()) {
            return;
        }
        json.writePropertyForValue("children");
        json.writeStartObject();
        children.forEach((name, tree) -> {
            json.writeEscapedPropertyForValue(name);
            json.writeStartObject();
            writeTreeContent(tree, true);
            json.writeEndObject();
        });
        json.writeEndObject();
    }

    private void writeTreeContent(SampleTree tree, boolean canUseRootContainer) {
        List<Sample> samples = tree.samples();
        switch (samples.size()) {
            case 0:
                break;
            case 1:
                if (canUseRootContainer) {
                    Sample sample = samples.get(0);
                    writeValue(sample.value(), "valueType");
                    json.writeInstantProperty(sample.timestamp(), "time");
                    break;
                }
                // Fallthrough to default case, writing single sample
                // inside the samples field due to existing timestamp at the root.
            default:
                writeSamples(samples);
                break;
        }
        writeChildren(tree.children());
    }

    private void writeType(MessageType type) {
        if (type == MessageType.DATA) {
            // Omit data type (default)
            return;
        }
        json.writePropertyForValue("type");
        json.writeString(convertMessageType(type));
    }

    private static String convertMessageType(MessageType type) {
        switch (type) {
            case DATA: return "data";
            case DELETION_REQUEST: return "delete";
            case REQUEST: return "read";
            case SUBSCRIPTION_DELETION: return "delete";
            case SUBSCRIPTION_EXCLUSION: return "exclude";
            case SUBSCRIPTION_INCLUSION: return "include";
            default:
                throw new IllegalArgumentException("Unknown message type: " + type);
        }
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

        // Note: We only need to add the value type for integers and data,
        // to distinguish them from doubles and strings
        // All other types can be identified from the JSON representation without an explicit type.

        json.writePropertyForValue("value");
        switch (value) {
            case Value.NullValue ignored -> json.writeNull();
            case Value.IntegerValue i -> {
                json.writeNumber(i.value());
                json.writePropertyForValue(typeField);
                json.writeString("integer");
            }
            case Value.DoubleValue d -> json.writeNumber(d.value());
            case Value.StringValue s -> json.writeString(s.value());
            case Value.DataValue data -> {
                json.writeBinary(data.value());
                json.writePropertyForValue(typeField);
                json.writeString("data");
            }
            case Value.PathValue path -> json.writeStringArray(path.value().getComponents());
        }
    }

    private void writeSamples(List<Sample> samples) {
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
