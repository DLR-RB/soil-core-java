package soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import soil.data.*;
import soil.messaging.Message;
import soil.messaging.MessageType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Timestamp;
import soil.data.Value;
import soil.data.ValueType;


class GenericJsonDeserializer {

    private final JsonDecoder json;

    private final JsonDecoder valueDecoder;

    private final @NotNull JsonKeyConverter converter;

    private final @NotNull Map<String, JsonKey> keys;

    GenericJsonDeserializer(byte @NotNull [] data, @NotNull JsonKeyConverter converter) {
        // Set th json reference for the other functions
        json = new JsonDecoder(data);
        this.converter = converter;
        this.keys = converter.keys().map();
        this.valueDecoder = new JsonDecoder();
    }

    public Message deserialize() throws IllegalStateException {
        MessageType messageType = MessageType.DATA;
        Path path = new Path();
        ValueType valueType = null;
        RawJsonValue rawValue = null;
        Instant time = null;
        List<Sample> samples = new ArrayList<>();
        Long count = null;
        Long depth = null;
        Instant end = null;
        Long id = null;
        Map<String, SampleTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();
            JsonKey key = keys.get(fieldName);
            // Note: if fields are present multiple times, then the last value wins
            switch (key) {
                case JsonKey.MESSAGE_TYPE -> messageType = converter.decodeMessageType(json);
                case JsonKey.PATH -> path = readPath(json);
                case JsonKey.VALUE -> rawValue = json.readRawValue();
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
        Value value = decodeValueWithType(rawValue, valueType);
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
        @Nullable ValueType valueType = null;
        @Nullable RawJsonValue rawValue = null;
        @Nullable Instant time = null;
        List<Sample> samples = new ArrayList<>();
        Map<String, SampleTree> children = Map.of();

        json.beginObject();
        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();
            JsonKey key = keys.get(fieldName);
            // Note: if fields are present multiple times, then the last value wins
            switch (key) {
                case JsonKey.VALUE -> rawValue = json.readRawValue();
                case JsonKey.VALUE_TYPE -> valueType = readValueType();
                case JsonKey.TIME -> time = readInstant();
                case JsonKey.SAMPLES -> readSamples(samples);
                case JsonKey.CHILDREN -> children = readChildren();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }
        // Convert value based on value type, and ensure that it matches the provided type
        Value value = decodeValueWithType(rawValue, valueType);
        if (value != null) {
            samples.add(new Sample(value, time));
        }
        return new SampleTree(samples, children);
    }

    private Path readPath(JsonDecoder decoder) throws IllegalStateException {
        if (decoder.isNull()) {
            return new Path();
        }
        decoder.beginArray();

        List<String> components = new ArrayList<>();
        while (decoder.hasNextArrayElement()) {
            String component = decoder.readString();
            components.add(component);
        }
        return new Path(components);
    }

    private @NotNull Value readValueWithoutType(JsonDecoder decoder) throws IllegalStateException {
        if (decoder.isNull()) {
            return new Value.NullValue();
        }
        if (decoder.isString()) {
            String value = decoder.readString();
            return new Value.StringValue(value); // Might be converted to data
        }
        if (decoder.isArrayStart()) {
            Path path = readPath(decoder);
            return new Value.PathValue(path);
        }
        if (decoder.isObjectStart()) {
            throw new IllegalStateException("Found object for field 'value'");
        }
        double value = decoder.readDouble();
        return new Value.DoubleValue(value); // Might be converted to integer
    }

    private @Nullable Value decodeValueWithType(@Nullable RawJsonValue rawValue, @Nullable ValueType type) throws IllegalStateException {
        if (type == null) {
            if (rawValue == null) {
                return null;
            }
            // No type specified, so use the (potentially null) value
            valueDecoder.load(rawValue);
            return readValueWithoutType(valueDecoder);
        }
        if (rawValue == null) {
            if (type == ValueType.NULL) {
                return Value.nullValue();
            }
            throw new IllegalStateException("No value for specified type " + type);
        }

        valueDecoder.load(rawValue);
        return decodeValueWithType(valueDecoder, type);
    }

    private @NotNull Value decodeValueWithType(@NotNull JsonDecoder decoder, @NotNull ValueType type) throws IllegalStateException {
        return switch (type) {
            case NULL: {
                if (decoder.isNull()) {
                    yield new Value.NullValue();
                }
                throw new IllegalStateException("Found 'valueType' = NULL" + ", but 'value' is not null");
            }
            case INTEGER: {
                long value = decoder.readLong();
                yield new Value.IntegerValue(value);
            }

            case DOUBLE: {
                double value = decoder.readDouble();
                yield new Value.DoubleValue(value);
            }

            case STRING: {
                String value = decoder.readString();
                yield new Value.StringValue(value);
            }

            case DATA: {
                String value = decoder.readString();
                try {
                    byte[] data = Base64.getDecoder().decode(value);
                    yield new Value.DataValue(data);
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException("Found 'valueType' = DATA, but 'value' is not base64: " + value);
                }
            }

            case PATH: {
                Path value = readPath(decoder);
                yield new Value.PathValue(value);
            }

            case LIST: {
                List<Value> value = decodeList(decoder);
                yield new Value.ListValue(value);
            }

            case MAP: {
                Map<String, Value> value = decodeMap(decoder);
                yield new Value.MapValue(value);
            }
        };
    }

    private List<Value> decodeList(JsonDecoder decoder) {
        decoder.beginArray();
        List<Value> result = new ArrayList<>();
        while (decoder.hasNextArrayElement()) {
            ValueType valueType = converter.decodeValueType(decoder);
            if (!decoder.hasNextArrayElement()) {
                throw new IllegalStateException("Found 'valueType' = LIST, but no value to decode after type");
            }
            Value value = decodeValueWithType(decoder, valueType);
            result.add(value);
        }
        return result;
    }

    private Map<String, Value> decodeMap(JsonDecoder decoder) {
        decoder.beginArray();
        Map<String, Value> result = new HashMap<>();
        while (decoder.hasNextArrayElement()) {
            String key = decoder.readString();
            if (!decoder.hasNextArrayElement()) {
                throw new IllegalStateException("Found 'valueType' = MAP, but no type to decode after key");
            }
            ValueType valueType = converter.decodeValueType(decoder);
            if (!decoder.hasNextArrayElement()) {
                throw new IllegalStateException("Found 'valueType' = LIST, but no value to decode after type");
            }
            Value value = decodeValueWithType(decoder, valueType);
            result.put(key, value);
        }
        return result;
    }

    private ValueType readValueType() {
        return converter.decodeValueType(json);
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
        RawJsonValue rawValue = null;
        Instant time = null;

        while (json.hasNextField()) {
            String fieldName = json.nextFieldName();
            JsonKey key = keys.get(fieldName);
            // Note: if fields are present multiple times, then the last value wins
            switch (key) {
                case JsonKey.VALUE -> rawValue = json.readRawValue();
                case JsonKey.VALUE_TYPE -> valueType = readValueType();
                case JsonKey.TIME -> time = readInstant();
                // Ignore unknown fields
                default -> json.skipValue();
            }
        }

        // Convert value based on value type, and ensure that it matches the provided type
        Value value = decodeValueWithType(rawValue, valueType);

        if (value == null) {
            throw new IllegalStateException("Missing 'value' for element in 'samples'");
        }
        if (time == null) {
            throw new IllegalStateException("Missing 'time' for element in 'samples'");
        }
        return new Sample(value, time);
    }
}
