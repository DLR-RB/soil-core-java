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

class CompactJsonSerializer {

    private final @NotNull JsonEncoder json;

    public CompactJsonSerializer() {
        // Prepare the generator reference for the other functions
        json = new JsonEncoder();
    }

    public byte[] serialize(Message message) {
        // Begin the top-level message
        json.writeStartObject();

        writeType(message.type());
        writePath(message.path());
        json.writeIntegerProperty(message.count(), CompactJsonKey.COUNT);
        json.writeIntegerProperty(message.depth(), CompactJsonKey.DEPTH);
        json.writeInstantProperty(message.end(), CompactJsonKey.END);
        json.writeIntegerProperty(message.id(), CompactJsonKey.ID);
        Instant time = message.time();
        writeTreeContent(message.tree(), time == null);
        json.writeInstantProperty(time, CompactJsonKey.TIME);

        // End the top-level message
        json.writeEndObject();

        // Encode the JSON result
        return json.getBytes();
    }

    private void writeChildren(Map<String, SampleTree> children) {
        if (children.isEmpty()) {
            return;
        }
        json.writePropertyForValue(CompactJsonKey.CHILDREN);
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
                    writeValue(sample.value());
                    json.writeInstantProperty(sample.timestamp(), CompactJsonKey.TIME);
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
        json.writePropertyForValue(CompactJsonKey.MESSAGE_TYPE);
        json.writeNumber(convertMessageType(type));
    }

    private static int convertMessageType(MessageType type) {
        return switch (type) {
            case DATA -> 0;
            case REQUEST -> 1;
            case DELETION_REQUEST -> 2;
            case SUBSCRIPTION_INCLUSION -> 3;
            case SUBSCRIPTION_EXCLUSION -> 4;
            case SUBSCRIPTION_DELETION -> 5;
        };
    }

    /** Add path if not empty, as list of strings */
    private void writePath(Path path) {
        if (path.isEmpty()) {
            return;
        }
        json.writeStringArrayProperty(path.getComponents(), CompactJsonKey.PATH);
    }

    /** Add the value if not null, as an array with the type */
    private void writeValue(@Nullable Value value) {
        if (value == null) {
            return;
        }

        // Note: We only need to add the value type for integers and data,
        // to distinguish them from doubles and strings
        // All other types can be identified from the JSON representation without an explicit type.

        json.writePropertyForValue(CompactJsonKey.VALUE);
        switch (value) {
            case Value.NullValue ignored -> json.writeNull();
            case Value.IntegerValue i -> {
                json.writeNumber(i.value());
                json.writePropertyForValue(CompactJsonKey.VALUE_TYPE);
                json.writeNumber(1); // type integer
            }
            case Value.DoubleValue d -> json.writeNumber(d.value());
            case Value.StringValue s -> json.writeString(s.value());
            case Value.DataValue data -> {
                json.writeBinary(data.value());
                json.writePropertyForValue(CompactJsonKey.VALUE_TYPE);
                json.writeNumber(4); // type data
            }
            case Value.PathValue path -> json.writeStringArray(path.value().getComponents());
        }
    }

    private void writeSamples(List<Sample> samples) {
        json.writeArrayPropertyStart(CompactJsonKey.SAMPLES);
        for (Sample sample : samples) {
            json.writeStartObject();

            writeValue(sample.value());
            json.writeInstantProperty(sample.timestamp(), CompactJsonKey.TIME);

            json.writeEndObject();
        }
        json.writeEndArray();
    }
}
