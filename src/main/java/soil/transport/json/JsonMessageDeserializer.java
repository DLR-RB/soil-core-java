package soil.transport.json;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.MessageTree;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.primitives.ValueType;
import soil.primitives.Timestamp;

class JsonMessageDeserializer {

    private @Nullable JsonDecoder json;

    public Message deserialize(byte[] data ) throws IllegalStateException {
        // Set th json reference for the other functions
        json = new JsonDecoder(data);

        MessageType messageType = MessageType.DATA;
        Path path = new Path();
        ValueType valueType = null;
        Value value = null;
        Instant time = null;
        List<Sample> samples = new ArrayList<Sample>();
        Long count = null;
        Long depth = null;
        Instant end = null;
        Long id = null;
        Map<String, MessageTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();

            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case "type" -> messageType = readType();
                case "path" -> path = readPath();
                case "value" -> value = readValueWithoutType();
                case "valueType" -> valueType = readValueType();
                case "time" -> time = readInstant();
                case "samples" -> readSamples(samples);
                case "count" -> count = readInteger();
                case "depth" -> depth = readInteger();
                case "end" -> end = readInstant();
                case "id" -> id = readInteger();
                case "children" -> children = readChildren();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }

        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);

        return new Message(
            messageType,
            path,
            new MessageTree(value, time, samples, children),
            count,
            depth,
            end,
            id);
    }

    private Map<String, MessageTree> readChildren() throws IllegalStateException {
        Map<String, MessageTree> children = new HashMap<>();

        json.beginObject();
        while (json.hasNextField()) {
            String name = json.nextFieldName();
            MessageTree tree = readTree();
            children.put(name, tree);
        }
        if (children.isEmpty()) {
            return Map.of();
        }
        return children;

    }

    private MessageTree readTree() throws IllegalStateException {
        ValueType valueType = null;
        Value value = null;
        Instant time = null;
        List<Sample> samples = new ArrayList<Sample>();
        Map<String, MessageTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();

            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case "value" -> value = readValueWithoutType();
                case "valueType" -> valueType = readValueType();
                case "time" -> time = readInstant();
                case "samples" -> readSamples(samples);
                case "children" -> children = readChildren();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }
        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);
        return new MessageTree(value, time, samples, children);
    }

    private MessageType readType() {
        if (json.isNull()) {
            return MessageType.DATA;
        }
        long rawType = json.readLong();
        return MessageType.fromCode((int) rawType);
    }

    private Path readPath() throws IllegalStateException {
        if (json.isNull()) {
            return new Path();
        }
        json.beginArray();

        List<String> components = new ArrayList<>();
        while (json.hasNextArrayElement()) {
            String component = json.readString();
            components.add(component);
        }
        return new Path(components);
    }

    private Value readValueWithoutType() throws IllegalStateException {
        if (json.isNull()) {
            return new Value.NullValue();
        }
        if (json.isString()) {
            String value = json.readString();
            return new Value.StringValue(value); // Might be converted to data
        }
        if (json.isArrayStart()) {
            Path path = readPath();
            return new Value.PathValue(path);
        }
        if (json.isObjectStart()) {
            throw new IllegalStateException("Found object for field 'value'");
        }
        double value = json.readDouble();
        return new Value.DoubleValue(value); // Might be converted to integer
    }

    private Value validateValueWithType(@Nullable Value value, @Nullable ValueType type) throws IllegalStateException {
        if (type == null) {
            // No type specified, so use the (potentially null) value
            return value;
        }

        // Convert ambiguous types if specified, check that type matches present value
        switch (type) {
            case DATA: {
                if (value instanceof Value.StringValue s) {
                    String v = s.value();
                    try {
                        byte[] data = Base64.getDecoder().decode(v);
                        return new Value.DataValue(data);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalStateException("Found 'valueType' = DATA, but 'value' is not base64: " + value);
                    }
                } else {
                    throw new IllegalStateException("Found 'valueType' = DATA, but 'value' is " + value);
                }
            }

            case INTEGER: {
                if (value instanceof Value.DoubleValue d) {
                    double v = d.value();
                    // Check for representable values
                    if (Double.isNaN(v) || Double.isInfinite(v)) {
                        throw new IllegalStateException("Found 'valueType' = INTEGER, but 'value' is not representable as an integer: "  + value);
                    }
                    // Check for integer values
                    double rounded = Math.rint(v);
                    if (rounded != v) {
                        throw new IllegalStateException("Found 'valueType' = INTEGER, but 'value' is not representable as an integer: "  + value);
                    }
                    return new Value.IntegerValue((long) v);
                } else {
                    throw new IllegalStateException("Found 'valueType' = INTEGER, but 'value' is " + value);
                }
            }

            case NULL: {
                if (value == null) {
                    return new Value.NullValue();
                }
                throw new IllegalStateException("Found 'valueType' = NULL" + ", but 'value' is not null: " + value);
            }

            default: {
                // Check that now the value type matches the value, otherwise the type does not fit the encoding.
                if (type != value.getValueType()) {
                    throw new IllegalStateException("Found 'valueType' = " + type + ", but 'value' is " + value);
                }
            }
        }
        return value;
    }

    private ValueType readValueType() {
        if (json.isNull()) {
            return null;
        }
        int rawType = (int) json.readLong();
        return ValueType.fromInt(rawType);
    }

    private Instant readInstant() throws IllegalStateException {
        if (json.isNull()) {
            return null;
        }
        double rawTimestamp = json.readDouble();
        return Timestamp.fromUnix(rawTimestamp);
    }

    private Long readInteger() throws IllegalStateException {
        if (json.isNull()) {
            return null;
        }
        long value = json.readLong();
        return Long.valueOf(value);
    }

    private void readSamples(List<Sample> samples) throws IllegalStateException {
        json.beginArray();
        while (json.hasNextArrayElement()) {
            Sample sample = readSample();
            samples.add(sample);
        }
    }

    private Sample readSample() throws IllegalStateException {
        json.beginObject();
        ValueType valueType = null;
        Value value = null;
        Instant time = null;

        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();

            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case "value" -> value = readValueWithoutType();
                case "type" -> valueType = readValueType();
                case "time" -> time = readInstant();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }

        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);

        if (value == null) {
            throw new IllegalStateException("Missing 'value' for element in 'samples'");
        }
        if (time == null) {
            throw new IllegalStateException("Missing 'time' for element in 'samples'");
        }
        return new Sample(value, time);
    }
}
