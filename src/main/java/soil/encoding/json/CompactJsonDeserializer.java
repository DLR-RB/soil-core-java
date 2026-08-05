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

class CompactJsonDeserializer {

    private final JsonDecoder json;

    CompactJsonDeserializer(byte @NotNull [] data) {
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
                case CompactJsonKey.MESSAGE_TYPE -> messageType = readType();
                case CompactJsonKey.PATH -> path = readPath();
                case CompactJsonKey.VALUE -> value = readValueWithoutType();
                case CompactJsonKey.VALUE_TYPE -> valueType = readValueType();
                case CompactJsonKey.TIME -> time = readInstant();
                case CompactJsonKey.SAMPLES -> readSamples(samples);
                case CompactJsonKey.COUNT -> count = readNonNegativeInteger();
                case CompactJsonKey.DEPTH -> depth = readNonNegativeInteger();
                case CompactJsonKey.END -> end = readInstant();
                case CompactJsonKey.ID -> id = readNonNegativeInteger();
                case CompactJsonKey.CHILDREN -> children = readChildren();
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
                case CompactJsonKey.VALUE -> value = readValueWithoutType();
                case CompactJsonKey.VALUE_TYPE -> valueType = readValueType();
                case CompactJsonKey.TIME -> time = readInstant();
                case CompactJsonKey.SAMPLES -> readSamples(samples);
                case CompactJsonKey.CHILDREN -> children = readChildren();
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
        long rawType = json.readLong();
        return switch ((int) rawType) { // TODO: Prevent crashes
            case 0 -> MessageType.DATA;
            case 1 -> MessageType.REQUEST;
            case 2 -> MessageType.DELETION_REQUEST;
            case 3 -> MessageType.SUBSCRIPTION_INCLUSION;
            case 4 -> MessageType.SUBSCRIPTION_EXCLUSION;
            case 5 -> MessageType.SUBSCRIPTION_DELETION;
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
        int rawType = Math.toIntExact(json.readLong());
        return switch (rawType) {
            case 0 -> ValueType.NULL;
            case 1 -> ValueType.INTEGER;
            case 2 -> ValueType.DOUBLE;
            case 3 -> ValueType.STRING;
            case 4 -> ValueType.DATA;
            case 5 -> ValueType.PATH;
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
                case CompactJsonKey.VALUE -> value = readValueWithoutType();
                case CompactJsonKey.VALUE_TYPE -> valueType = readValueType();
                case CompactJsonKey.TIME -> time = readInstant();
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
