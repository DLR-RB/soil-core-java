package soil.encoding.json;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Timestamp;
import soil.data.Value;
import soil.data.ValueType;
import soil.messaging.Message;
import soil.messaging.MessageType;

class JsonMessageDeserializer {

    private final JsonDecoder json;

    JsonMessageDeserializer(byte @NotNull [] data) {
        // Set th json reference for the other functions
        json = new JsonDecoder(data);
    }

    public Message deserialize() throws IllegalStateException {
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
        Map<String, SampleTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();
            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case JsonKey.MESSAGE_TYPE -> messageType = readType();
                case JsonKey.PATH -> path = readPath();
                case JsonKey.VALUE -> value = readValueWithoutType();
                case JsonKey.VALUE_TYPE -> valueType = readValueType();
                case JsonKey.TIME -> time = readInstant();
                case JsonKey.SAMPLES -> readSamples(samples);
                case JsonKey.COUNT -> count = readNonNegativeInteger();
                case JsonKey.DEPTH -> depth = readNonNegativeInteger();
                case JsonKey.END -> end = readInstant();
                case JsonKey.ID -> id = readNonNegativeInteger();
                case JsonKey.CHILDREN -> children = readChildren();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }

        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);
        if (value != null) {
            samples.add(new Sample(value, time));
        }

        return new Message(
            messageType,
            path,
            new SampleTree(samples, children),
            (value == null) ? time : null,
            count,
            depth,
            end,
            id);
    }

    private Map<String, SampleTree> readChildren() throws IllegalStateException {
        Map<String, SampleTree> children = new HashMap<>();

        json.beginObject();
        while (json.hasNextField()) {
            String name = json.nextFieldName();
            SampleTree tree = readTree();
            children.put(name, tree);
        }
        if (children.isEmpty()) {
            return Map.of();
        }
        return children;
    }

    private SampleTree readTree() throws IllegalStateException {
        ValueType valueType = null;
        Value value = null;
        Instant time = null;
        List<Sample> samples = new ArrayList<Sample>();
        Map<String, SampleTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();

            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case JsonKey.VALUE -> value = readValueWithoutType();
                case JsonKey.VALUE_TYPE -> valueType = readValueType();
                case JsonKey.TIME -> time = readInstant();
                case JsonKey.SAMPLES -> readSamples(samples);
                case JsonKey.CHILDREN -> children = readChildren();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }
        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);
        if (value != null) {
            samples.add(new Sample(value, time));
            // Note: Timestamps without a value will be ignored
        }
        return new SampleTree(samples, children);
    }

    private MessageType readType() {
        if (json.isNull()) {
            return MessageType.DATA;
        }
        String rawType = json.readString();
        return switch (rawType) {
            case "data" -> MessageType.DATA;
            case "read" -> MessageType.REQUEST;
            case "delete" -> MessageType.DELETION_REQUEST;
            case "include" -> MessageType.SUBSCRIPTION_INCLUSION;
            case "exclude" -> MessageType.SUBSCRIPTION_EXCLUSION;
            case "clear" -> MessageType.SUBSCRIPTION_DELETION;
            default -> throw new IllegalArgumentException("Unknown message type: " + rawType);
        };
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
                if (value instanceof Value.StringValue(String v)) {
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
                if (value instanceof Value.DoubleValue(double v)) {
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
                if (value == null) {
                    throw new IllegalStateException("Found 'valueType' = " + type + ", but 'value' is null");
                }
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
        String rawType = json.readString();
        return switch (rawType) {
            case "null" -> ValueType.NULL;
            case "data" -> ValueType.DATA;
            case "integer" -> ValueType.INTEGER;
            case "double" -> ValueType.DOUBLE;
            case "string" -> ValueType.STRING;
            case "path" -> ValueType.PATH;
            default -> throw new IllegalArgumentException("Unknown message type: '" + rawType + "'");
        };
    }

    private Instant readInstant() throws IllegalStateException {
        if (json.isNull()) {
            return null;
        }
        double rawTimestamp = json.readDouble();
        return Timestamp.fromUnix(rawTimestamp);
    }

    private Long readNonNegativeInteger() throws IllegalStateException {
        if (json.isNull()) {
            return null;
        }
        long value = json.readLong();
        if (value < 0) {
            return 0L;
        }
        return value;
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
                case JsonKey.VALUE -> value = readValueWithoutType();
                case JsonKey.SAMPLE_TYPE -> valueType = readValueType();
                case JsonKey.TIME -> time = readInstant();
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
