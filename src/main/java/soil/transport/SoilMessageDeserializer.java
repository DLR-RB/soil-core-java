package soil.transport;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.primitives.ValueType;
import soil.primitives.Timestamp;

public class SoilMessageDeserializer extends ValueDeserializer<Message> {

    private @Nullable JsonParser json;

    @Override
    public Message deserialize(JsonParser p, DeserializationContext ctx) throws JacksonException {
        // Set th json reference for the other functions
        json = p;
        return decode(ctx);
    }

    private Message decode(DeserializationContext ctx) {

        // Expect a top-level object
        if (!json.isExpectedStartObjectToken()) {
            // Throws
            ctx.reportInputMismatch(Message.class, "Expected top-level message object");
        }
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

        JsonToken token = json.nextToken(); // Advance to first field
        while (token != JsonToken.END_OBJECT) {

            if (token != JsonToken.PROPERTY_NAME) {
                ctx.reportWrongTokenException(handledType(), JsonToken.PROPERTY_NAME, "Expected field name, got " + token);
            }
            String fieldName = json.currentName();
            json.nextToken(); // move to field value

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
                // Ignore unknown fields
                default -> json.skipChildren();
            }

            token = json.nextToken();  // move to next field or END_OBJECT
        }

        // Convert value based on value type, and ensure that it matches the provided type
        value = validateValueWithType(value, valueType);

        return new Message(
            messageType,
            path,
            value,
            time,
            samples,
            count,
            depth,
            end,
            id);
    }

    private MessageType readType() throws JacksonException {
        if (json.currentToken() == JsonToken.VALUE_NULL) {
            return MessageType.DATA;
        }
        int rawType = json.getIntValue();
        return MessageType.fromCode(rawType);
    }

    private Path readPath() throws JacksonException {
        if (json.currentToken() == JsonToken.VALUE_NULL) {
            return new Path();
        }
        if (json.currentToken() != JsonToken.START_ARRAY) {
            throw new IllegalStateException("Unexpected token for field 'path': " + json.currentToken());
        }
        List<String> components = new ArrayList<>();
        while (json.nextToken() != JsonToken.END_ARRAY) {
            components.add(json.getString());
        }
        //List<String> components = json.readValueAs(new TypeReference<List<String>>() {});
        return new Path(components);
    }

    private Value readValueWithoutType() throws JacksonException {
        switch (json.currentToken()) {
            case VALUE_NUMBER_INT, VALUE_NUMBER_FLOAT -> {
                double value = json.getDoubleValue();
                return new Value.DoubleValue(value); // Might be converted to integer
            }
            case VALUE_STRING -> {
                String value = json.getString();
                return new Value.StringValue(value); // Might be converted to data
            }
            case VALUE_NULL -> {
                return new Value.NullValue();
            }
            case START_ARRAY -> {
                Path path = readPath();
                return new Value.PathValue(path);
            }
            default -> {
                throw new IllegalStateException("Unexpected token for field 'value': " + json.currentToken());
            }
        }
    }

    private Value validateValueWithType(Value value, ValueType type) throws IllegalStateException {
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
                        value = new Value.DataValue(data);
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
                    value = new Value.IntegerValue((long) v);
                } else {
                    throw new IllegalStateException("Found 'valueType' = INTEGER, but 'value' is " + value);
                }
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
        if (json.currentToken() == JsonToken.VALUE_NULL) {
            return null;
        }
        int rawType = json.getIntValue();
        return ValueType.fromInt(rawType);
    }

    private Instant readInstant() throws JacksonException {
        if (json.currentToken() == JsonToken.VALUE_NULL) {
            return null;
        }
        double rawTimestamp = json.getDoubleValue();
        return Timestamp.fromUnix(rawTimestamp);
    }

    private Long readInteger() throws JacksonException {
        if (json.currentToken() == JsonToken.VALUE_NULL) {
            return null;
        }
        long value = json.getLongValue();
        return Long.valueOf(value);
    }

    private void readSamples(List<Sample> samples) throws JacksonException {
        if (!json.isExpectedStartArrayToken()) {
            throw new IllegalStateException("Expected array start for field 'samples', not " + json.currentToken());
        }

        JsonToken token = json.nextToken(); // Advance to first field
        while (token != JsonToken.END_ARRAY) {
            Sample sample = readSample();
            samples.add(sample);

            token = json.nextToken();
        }
    }

    private Sample readSample() throws JacksonException {
        if (!json.isExpectedStartObjectToken()) {
            throw new IllegalStateException("Expected object start for element in 'samples', not " + json.currentToken());
        }
        ValueType valueType = null;
        Value value = null;
        Instant time = null;

        JsonToken token = json.nextToken(); // Advance to first field
        while (token != JsonToken.END_OBJECT) {
            String fieldName = json.currentName();
            json.nextToken(); // move to field value

            // Note: if fields are present multiple times, then the last value wins
            switch (fieldName) {
                case "value" -> value = readValueWithoutType();
                case "valueType" -> valueType = readValueType();
                case "time" -> time = readInstant();
                // Ignore unknown fields
                default -> json.skipChildren();
            }

            token = json.nextToken();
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
