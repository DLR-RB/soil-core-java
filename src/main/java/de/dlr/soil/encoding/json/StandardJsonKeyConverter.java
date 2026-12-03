package de.dlr.soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.messaging.MessageType;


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

    public @NotNull ValueType decodeValueType(@NotNull JsonNode node) throws DecodingException {
        if (!(node instanceof JsonNode.JsonString(String rawType))) {
            throw new DecodingException("Value type must be a string, found " + node.typeName());
        }
        return decodeValueType(rawType);
    }

    public @NotNull MessageType decodeMessageType(@NotNull JsonNode node) throws DecodingException {
        if (!(node instanceof JsonNode.JsonString(String rawType))) {
            throw new DecodingException("Message type must be a string, found " + node.typeName());
        }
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
            default -> throw new DecodingException("Unknown value type: '" + rawType + "'");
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
            default -> throw new DecodingException("Unknown message type: '" + rawType + "'");
        };
    }
}
