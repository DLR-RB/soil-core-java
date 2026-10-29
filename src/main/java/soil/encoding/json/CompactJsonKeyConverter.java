package soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import soil.data.ValueType;
import soil.messaging.MessageType;


class CompactJsonKeyConverter implements JsonKeyConverter {

    public JsonKeys keys() {
        // Notes:
        // - 'h' is for 'hint', since 't' is already used for TIME
        // - 'n' is for 'nodes', because 'c' is already used for COUNT
        return new JsonKeys(
                "m",
                "p",
                "v",
                "h",
                "t",
                "s",
                "c",
                "d",
                "e",
                "i",
                "n"
        );
    }

    @Override
    public void encodeMessageType(MessageType type, JsonEncoder encoder) {
        int converted = encodeMessageType(type);
        encoder.writeNumber(converted);
    }

    @Override
    public @NotNull MessageType decodeMessageType(JsonDecoder decoder) throws IllegalArgumentException {
        long rawLong = decoder.readLong();
        int rawType;
        try {
            rawType = Math.toIntExact(rawLong);
        } catch  (ArithmeticException e) {
            throw new IllegalArgumentException("Unknown message type: " + rawLong);
        }
        return decodeMessageType(rawType);
    }

    @Override
    public void encodeValueType(ValueType type, JsonEncoder encoder) {
        int converted = convertValueType(type);
        encoder.writeNumber(converted);
    }

    @Override
    public @NotNull ValueType decodeValueType(JsonDecoder decoder) throws IllegalArgumentException {
        long  rawLong = decoder.readLong();
        int rawType;
        try {
            rawType = Math.toIntExact(rawLong);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Unknown value type: " + rawLong);
        }
        return decodeValueType(rawType);
    }

    private static int encodeMessageType(MessageType type) {
        return switch (type) {
            case DATA -> 0;
            case REQUEST -> 1;
            case DELETION_REQUEST -> 2;
            case SUBSCRIPTION_INCLUSION -> 3;
            case SUBSCRIPTION_EXCLUSION -> 4;
            case SUBSCRIPTION_DELETION -> 5;
        };
    }

    private static @NotNull MessageType decodeMessageType(int rawType) {
        return switch (rawType) {
            case 0 -> MessageType.DATA;
            case 1 -> MessageType.REQUEST;
            case 2 -> MessageType.DELETION_REQUEST;
            case 3 -> MessageType.SUBSCRIPTION_INCLUSION;
            case 4 -> MessageType.SUBSCRIPTION_EXCLUSION;
            case 5 -> MessageType.SUBSCRIPTION_DELETION;
            default -> throw new IllegalArgumentException("Unknown message type: " + rawType);
        };
    }

    private static int convertValueType(ValueType type) {
        return switch (type) {
            case NULL -> 0;
            case INTEGER -> 1;
            case DOUBLE -> 2;
            case STRING -> 3;
            case DATA -> 4;
            case PATH -> 5;
            case LIST -> 6;
            case MAP -> 7;
        };
    }

    private static @NotNull ValueType decodeValueType(int rawType) {
        return switch (rawType) {
            case 0 -> ValueType.NULL;
            case 1 -> ValueType.INTEGER;
            case 2 -> ValueType.DOUBLE;
            case 3 -> ValueType.STRING;
            case 4 -> ValueType.DATA;
            case 5 -> ValueType.PATH;
            case 6 -> ValueType.LIST;
            case 7 -> ValueType.MAP;
            default -> throw new IllegalArgumentException("Unknown value type: '" + rawType + "'");
        };
    }
}