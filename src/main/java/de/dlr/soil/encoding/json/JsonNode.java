package de.dlr.soil.encoding.json;

import java.util.List;
import java.util.Map;

/**
 * A parsed JSON value.
 */
sealed interface JsonNode {

    /**
     * A JSON object. Duplicate keys are resolved during parsing, so that the last occurrence is used.
     * @param fields The fields of the object
     */
    record JsonObject(Map<String, JsonNode> fields) implements JsonNode { }

    /**
     * A JSON array.
     * @param elements The elements of the array
     */
    record JsonArray(List<JsonNode> elements) implements JsonNode { }

    /**
     * A JSON string.
     * @param value The decoded string
     */
    record JsonString(String value) implements JsonNode { }

    /**
     * A JSON number, stored as the validated text of the number
     * to allow decoding as an integer or a double without loss.
     * @param text The number as it appears in the JSON data
     */
    record JsonNumber(String text) implements JsonNode { }

    /**
     * A JSON boolean.
     * @param value The boolean value
     */
    record JsonBoolean(boolean value) implements JsonNode { }

    /**
     * A JSON null value.
     */
    record JsonNull() implements JsonNode { }

    /**
     * A short description of the node type for error messages.
     * @return The name of the JSON type
     */
    default String typeName() {
        return switch (this) {
            case JsonObject ignored -> "object";
            case JsonArray ignored -> "array";
            case JsonString ignored -> "string";
            case JsonNumber ignored -> "number";
            case JsonBoolean ignored -> "boolean";
            case JsonNull ignored -> "null";
        };
    }
}
