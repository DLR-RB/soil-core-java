package soil.encoding.json;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Value;
import soil.messaging.Message;
import soil.messaging.MessageType;

class JsonMessageSerializer {

    private final @NotNull JsonEncoder json;

    public JsonMessageSerializer() {
        // Prepare the generator reference for the other functions
        json = new JsonEncoder();
    }

    public byte[] serialize(Message message) {
        // Begin the top-level message
        json.writeStartObject();

        writeType(message.type());
        writePath(message.path());
        json.writeIntegerProperty(message.count(), JsonKey.COUNT);
        json.writeIntegerProperty(message.depth(), JsonKey.DEPTH);
        json.writeInstantProperty(message.end(), JsonKey.END);
        json.writeIntegerProperty(message.id(), JsonKey.ID);
        Instant time = message.time();
        writeTreeContent(message.tree(), time == null);
        json.writeInstantProperty(time, JsonKey.TIME);

        // End the top-level message
        json.writeEndObject();

        // Encode the JSON result
        return json.getBytes();
    }

    private void writeChildren(Map<String, SampleTree> children) {
        if (children.isEmpty()) {
            return;
        }
        json.writePropertyForValue(JsonKey.CHILDREN);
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
                    Sample sample = samples.getFirst();
                    writeValue(sample.value(), JsonKey.VALUE_TYPE);
                    json.writeInstantProperty(sample.timestamp(), JsonKey.TIME);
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
        json.writePropertyForValue(JsonKey.MESSAGE_TYPE);
        json.writeString(convertMessageType(type));
    }

    private static String convertMessageType(MessageType type) {
        return switch (type) {
            case DATA -> "data";
            case DELETION_REQUEST -> "delete";
            case REQUEST -> "read";
            case SUBSCRIPTION_DELETION -> "clear";
            case SUBSCRIPTION_EXCLUSION -> "exclude";
            case SUBSCRIPTION_INCLUSION -> "include";
            default -> throw new IllegalArgumentException("Unknown message type: " + type);
        };
    }

    /** Add path if not empty, as list of strings */
    private void writePath(Path path) {
        if (path.isEmpty()) {
            return;
        }
        json.writeStringArrayProperty(path.getComponents(), JsonKey.PATH);
    }

    /** Add the value if not null, as an array with the type */
    private void writeValue(@Nullable Value value, String typeField) {
        if (value == null) {
            return;
        }

        // Note: We only need to add the value type for integers and data,
        // to distinguish them from doubles and strings
        // All other types can be identified from the JSON representation without an explicit type.

        json.writePropertyForValue(JsonKey.VALUE);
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
        json.writeArrayPropertyStart(JsonKey.SAMPLES);
        for (Sample sample : samples) {
            json.writeStartObject();

            writeValue(sample.value(), JsonKey.SAMPLE_TYPE);
            json.writeInstantProperty(sample.timestamp(), JsonKey.TIME);

            json.writeEndObject();
        }
        json.writeEndArray();
    }
}
