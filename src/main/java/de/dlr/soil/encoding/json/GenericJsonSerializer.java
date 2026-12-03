package de.dlr.soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.data.*;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

import java.time.Instant;
import java.util.List;
import java.util.Map;


class GenericJsonSerializer {

    private final @NotNull JsonEncoder json;

    private final @NotNull JsonKeyConverter converter;

    private final @NotNull JsonKeys keys;

    public GenericJsonSerializer(@NotNull JsonKeyConverter converter) {
        // Prepare the generator reference for the other functions
        json = new JsonEncoder();
        this.converter = converter;
        keys = converter.keys();
    }

    public byte[] serialize(Message message) {
        // Begin the top-level message
        json.writeStartObject();

        writeType(message.type());
        writePath(message.path());
        json.writeIntegerProperty(message.count(), keys.COUNT());
        json.writeIntegerProperty(message.depth(), keys.DEPTH());
        json.writeInstantProperty(message.end(), keys.END());
        json.writeIntegerProperty(message.id(), keys.ID());
        Instant time = message.time();
        if (message.type() == MessageType.DATA) {
            // Data fields are only sent for data messages
            writeTreeContent(message.tree(), time == null);
        }
        json.writeInstantProperty(time, keys.TIME());

        // End the top-level message
        json.writeEndObject();

        // Encode the JSON result
        return json.getBytes();
    }

    private void writeChildren(Map<String, SampleTree> children) {
        if (children.isEmpty()) {
            return;
        }
        json.writePropertyForValue(keys.CHILDREN());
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
                    json.writeInstantProperty(sample.timestamp(), keys.TIME());
                    break;
                }
                // Fallthrough to default case, writing single sample
                // inside the samples field due to existing timestamp at the root.
            default:
                writeSamples(samples);
                break;
        }
        writeChildren(tree.children);
    }

    private void writeType(MessageType type) {
        if (type == MessageType.DATA) {
            // Omit data type (default)
            return;
        }
        json.writePropertyForValue(keys.MESSAGE_TYPE());
        converter.encodeMessageType(type, json);
    }

    /** Add path if not empty, as list of strings */
    private void writePath(Path path) {
        if (path.isEmpty()) {
            return;
        }
        json.writeStringArrayProperty(path.getComponents(), keys.PATH());
    }

    /** Add the value if not null, as an array with the type */
    private void writeValue(@Nullable Value value) {
        if (value == null) {
            return;
        }

        // Note: We only need to add the value type for integers and data,
        // to distinguish them from doubles and strings
        // All other types can be identified from the JSON representation without an explicit type.
        ValueType type = value.getValueType();
        boolean needsType = switch (value) {
            case Value.IntegerValue ignored -> true;
            case Value.DataValue ignored -> true;
            case Value.ListValue ignored -> true;
            case Value.MapValue ignored -> true;
            // Non-finite doubles are encoded as text, which requires the type
            case Value.DoubleValue d -> !Double.isFinite(d.value());
            default -> false;
        };
        if (needsType) {
            json.writePropertyForValue(keys.VALUE_TYPE());
            converter.encodeValueType(type, json);
        }
        json.writePropertyForValue(keys.VALUE());
        writePlainValue(value);
    }

    private void writeValueWithTypeInArray(@NotNull Value value) {
        converter.encodeValueType(value.getValueType(), json);
        writePlainValue(value);
    }

    private void writePlainValue(@NotNull Value value) {
        switch (value) {
            case Value.NullValue ignored -> json.writeNull();
            case Value.IntegerValue i -> json.writeNumber(i.value());
            case Value.DoubleValue d -> writeDouble(d.value());
            case Value.StringValue s -> json.writeString(s.value());
            case Value.DataValue data -> json.writeBinary(data.value());
            case Value.PathValue path -> json.writeStringArray(path.value().getComponents());
            case Value.ListValue list -> {
                json.writeStartArray();
                // Lists are encoded as pairs (type, value) in a single array
                for (Value v : list.value()) {
                    writeValueWithTypeInArray(v);
                }
                json.writeEndArray();
            }
            case Value.MapValue map -> {
                json.writeStartArray();
                // Maps are encoded as triplets (key, type, value) in a single array
                for (Map.Entry<String, Value> entry: map.value().entrySet()) {
                    json.writeString(entry.getKey());
                    json.addSeparatorIfNeeded();
                    writeValueWithTypeInArray(entry.getValue());
                }
                json.writeEndArray();
            }
        }
    }

    private void writeDouble(double value) {
        if (Double.isNaN(value)) {
            json.writeString("nan");
        } else if (value == Double.POSITIVE_INFINITY) {
            json.writeString("inf");
        } else if (value == Double.NEGATIVE_INFINITY) {
            json.writeString("-inf");
        } else {
            json.writeNumber(value);
        }
    }

    // MARK: Value encoding

    /**
     * Encode a value with its type, as a JSON array of type and value.
     * @param value The value to encode
     * @return The encoded value
     */
    public byte[] serializeTaggedValue(@NotNull Value value) {
        json.writeStartArray();
        writeValueWithTypeInArray(value);
        json.writeEndArray();
        return json.getBytes();
    }

    /**
     * Encode only the content of a value.
     * @param value The value to encode
     * @return The encoded value content
     */
    public byte[] serializeValueContent(@NotNull Value value) {
        writePlainValue(value);
        return json.getBytes();
    }

    private void writeSamples(List<Sample> samples) {
        json.writeArrayPropertyStart(keys.SAMPLES());
        for (Sample sample : samples) {
            json.writeStartObject();

            writeValue(sample.value());
            json.writeInstantProperty(sample.timestamp(), keys.TIME());

            json.writeEndObject();
        }
        json.writeEndArray();
    }
}
