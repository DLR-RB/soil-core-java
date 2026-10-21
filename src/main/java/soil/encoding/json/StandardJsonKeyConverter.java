package soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import soil.data.ValueType;
import soil.messaging.MessageType;


class StandardJsonKeyConverter implements JsonKeyConverter {

    public JsonKeys keys() {
        return new JsonKeys(
                "message",
                "path",
                "value",
                "type",
                "time",
                "samples",
                "count",
                "depth",
                "end",
                "id",
                "children"
        );
    }

    @Override
    public void encodeMessageType(MessageType type, JsonEncoder encoder) {
        String converted = encodeMessageType(type);
        encoder.writeString(converted);
    }

    @Override
    public void encodeValueType(ValueType type, JsonEncoder encoder) {
        String converted = encodeValueType(type);
        encoder.writeString(converted);
    }

    public @NotNull ValueType decodeValueType(JsonDecoder decoder) throws IllegalArgumentException {
        String rawType = decoder.readString();
        return decodeValueType(rawType);
    }

    public @NotNull MessageType decodeMessageType(JsonDecoder decoder) throws IllegalArgumentException {
        String rawType = decoder.readString();
        return decodeMessageType(rawType);
    }

    private static @NotNull String encodeMessageType(MessageType type) {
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

    private static @NotNull String encodeValueType(ValueType type) {
        return switch (type) {
            case NULL -> "null";
            case INTEGER -> "integer";
            case DOUBLE -> "double";
            case STRING -> "string";
            case DATA -> "data";
            case PATH -> "path";
            case LIST -> "list";
            case MAP -> "map";
        };
    }

    private static @NotNull ValueType decodeValueType(String rawType) {
        return switch (rawType) {
            case "null" -> ValueType.NULL;
            case "data" -> ValueType.DATA;
            case "integer" -> ValueType.INTEGER;
            case "double" -> ValueType.DOUBLE;
            case "string" -> ValueType.STRING;
            case "path" -> ValueType.PATH;
            case "list" -> ValueType.LIST;
            case "map" -> ValueType.MAP;
            default -> throw new IllegalArgumentException("Unknown message type: '" + rawType + "'");
        };
    }

    private static @NotNull MessageType decodeMessageType(String rawType) {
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
}
