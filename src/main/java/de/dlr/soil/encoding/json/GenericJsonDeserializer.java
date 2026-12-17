package de.dlr.soil.encoding.json;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Names;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

/**
 * Decodes messages and values from JSON, according to the rules of the JSON encoding specification.
 * The field names and type representations are provided by a {@link JsonKeyConverter}.
 */
final class GenericJsonDeserializer {

    private final @NotNull JsonKeyConverter converter;

    private final @NotNull Map<String, JsonKey> keys;

    GenericJsonDeserializer(@NotNull JsonKeyConverter converter) {
        this.converter = converter;
        this.keys = converter.keys().map();
    }

    // MARK: Messages

    /**
     * Decode a message.
     * @param data The JSON data
     * @return The decoded message
     * @throws DecodingException if the data is not a valid message
     */
    @NotNull Message deserialize(byte @NotNull [] data) throws DecodingException {
        JsonNode root = JsonParser.parse(data);
        if (!(root instanceof JsonNode.JsonObject object)) {
            throw new DecodingException("Message must be a JSON object, found " + root.typeName());
        }

        MessageType messageType = MessageType.DATA;
        Path path = new Path();
        Long count = null;
        Long depth = null;
        Instant end = null;
        Long id = null;

        for (Map.Entry<String, JsonNode> field : object.fields().entrySet()) {
            JsonKey key = keys.get(field.getKey());
            if (key == null) {
                continue; // Unknown fields are ignored
            }
            JsonNode node = field.getValue();
            switch (key) {
                case MESSAGE_TYPE -> messageType = converter.decodeMessageType(node);
                case PATH -> path = readPath(node);
                case COUNT -> count = readNonNegativeInteger(node, "count");
                case DEPTH -> depth = readNonNegativeInteger(node, "depth");
                case END -> end = readInstant(node, "end");
                case ID -> id = readInteger(node, "id");
                default -> { } // Data fields and time are handled below
            }
        }

        Instant time = readInstant(object.fields().get(keyName(JsonKey.TIME)), "time");
        SampleTree tree = SampleTree.empty();
        if (messageType == MessageType.DATA) {
            NodeContent content = readNode(object);
            tree = content.tree;
            // The last sample for each timestamp wins, and the value is read first
            tree.removeDuplicateSamples();
            if (content.hasValue) {
                // The time belongs to the value
                time = null;
            }
        }
        return new Message(messageType, path, tree, time, count, depth, end, id);
    }

    private record NodeContent(SampleTree tree, boolean hasValue) { }

    /**
     * Read the data fields of a node (top level or child).
     */
    private NodeContent readNode(JsonNode.JsonObject object) {
        Map<String, JsonNode> fields = object.fields();
        List<Sample> samples = new ArrayList<>();

        Sample sample = readSample(fields);
        if (sample != null) {
            samples.add(sample);
        }

        JsonNode samplesNode = fields.get(keyName(JsonKey.SAMPLES));
        if (samplesNode != null && !(samplesNode instanceof JsonNode.JsonNull)) {
            if (!(samplesNode instanceof JsonNode.JsonArray(List<JsonNode> elements))) {
                throw new DecodingException("Samples must be an array, found " + samplesNode.typeName());
            }
            for (JsonNode element : elements) {
                if (!(element instanceof JsonNode.JsonObject sampleObject)) {
                    throw new DecodingException("Samples must be objects, found " + element.typeName());
                }
                Sample s = readSample(sampleObject.fields());
                if (s != null) {
                    samples.add(s);
                }
            }
        }

        Map<String, SampleTree> children = Map.of();
        JsonNode childrenNode = fields.get(keyName(JsonKey.CHILDREN));
        if (childrenNode != null && !(childrenNode instanceof JsonNode.JsonNull)) {
            if (!(childrenNode instanceof JsonNode.JsonObject(Map<String, JsonNode> childFields))) {
                throw new DecodingException("Children must be an object, found " + childrenNode.typeName());
            }
            if (!childFields.isEmpty()) {
                children = new HashMap<>();
                for (Map.Entry<String, JsonNode> child : childFields.entrySet()) {
                    if (!(child.getValue() instanceof JsonNode.JsonObject childObject)) {
                        throw new DecodingException("Child '" + child.getKey() + "' must be an object");
                    }
                    children.put(Names.normalize(child.getKey()), readNode(childObject).tree);
                }
            }
        }
        return new NodeContent(new SampleTree(samples, children), sample != null);
    }

    /**
     * Read a sample from the value, type and time fields of an object.
     * @return The sample, or null, if neither a value nor the type null is present
     */
    private @Nullable Sample readSample(Map<String, JsonNode> fields) {
        JsonNode valueNode = fields.get(keyName(JsonKey.VALUE));
        JsonNode typeNode = fields.get(keyName(JsonKey.VALUE_TYPE));
        ValueType type = typeNode == null ? null : converter.decodeValueType(typeNode);

        Value value;
        if (valueNode == null) {
            if (type == null) {
                return null; // No sample at this node
            }
            if (type != ValueType.NULL) {
                throw new DecodingException("Missing value for type " + type);
            }
            value = Value.nullValue();
        } else if (type == null) {
            value = decodeUntypedValue(valueNode);
        } else {
            value = decodeValue(valueNode, type);
        }
        Instant time = readInstant(fields.get(keyName(JsonKey.TIME)), "time");
        return new Sample(value, time);
    }

    // MARK: Values

    /**
     * Decode a tagged value, i.e. a JSON array with the type and the value.
     * @param data The JSON data
     * @return The decoded value
     */
    @NotNull Value deserializeTaggedValue(byte @NotNull [] data) throws DecodingException {
        JsonNode root = JsonParser.parse(data);
        if (!(root instanceof JsonNode.JsonArray(List<JsonNode> elements)) || elements.size() != 2) {
            throw new DecodingException("Tagged value must be an array with two elements");
        }
        ValueType type = converter.decodeValueType(elements.get(0));
        return decodeValue(elements.get(1), type);
    }

    /**
     * Decode the content of a value with a known type.
     * @param data The JSON data
     * @param type The type of the value
     * @return The decoded value
     */
    @NotNull Value deserializeValueContent(byte @NotNull [] data, @NotNull ValueType type) throws DecodingException {
        return decodeValue(JsonParser.parse(data), type);
    }

    private @NotNull Value decodeUntypedValue(@NotNull JsonNode node) throws DecodingException {
        return switch (node) {
            case JsonNode.JsonNull ignored -> Value.nullValue();
            case JsonNode.JsonBoolean(boolean b) -> Value.of(b ? 1 : 0);
            case JsonNode.JsonNumber number -> Value.of(JsonNumbers.toDouble(number));
            case JsonNode.JsonString(String s) -> Value.of(s);
            case JsonNode.JsonArray array -> Value.of(readPathComponents(array));
            case JsonNode.JsonObject ignored -> throw new DecodingException("Objects are not valid values");
        };
    }

    private @NotNull Value decodeValue(@NotNull JsonNode node, @NotNull ValueType type) throws DecodingException {
        return switch (type) {
            case NULL -> {
                if (node instanceof JsonNode.JsonNull) {
                    yield Value.nullValue();
                }
                throw mismatch(node, type);
            }
            case INTEGER -> switch (node) {
                case JsonNode.JsonNumber number -> Value.of(JsonNumbers.toLong(number));
                case JsonNode.JsonBoolean(boolean b) -> Value.of(b ? 1 : 0);
                default -> throw mismatch(node, type);
            };
            case DOUBLE -> switch (node) {
                case JsonNode.JsonNumber number -> Value.of(JsonNumbers.toDouble(number));
                case JsonNode.JsonString(String s) -> Value.of(decodeNonFiniteDouble(s));
                default -> throw mismatch(node, type);
            };
            case STRING -> {
                if (node instanceof JsonNode.JsonString(String s)) {
                    yield Value.of(s);
                }
                throw mismatch(node, type);
            }
            case DATA -> {
                if (node instanceof JsonNode.JsonString(String s)) {
                    yield Value.of(decodeBase64(s));
                }
                throw mismatch(node, type);
            }
            case PATH -> {
                // A missing path field is an empty path, but null is not a path value
                if (node instanceof JsonNode.JsonNull) {
                    throw mismatch(node, type);
                }
                yield Value.of(readPath(node));
            }
            case LIST -> Value.of(decodeList(node));
            case MAP -> Value.of(decodeMap(node));
        };
    }

    private static double decodeNonFiniteDouble(String s) throws DecodingException {
        return switch (s) {
            case "nan" -> Double.NaN;
            case "inf" -> Double.POSITIVE_INFINITY;
            case "-inf" -> Double.NEGATIVE_INFINITY;
            default -> throw new DecodingException("Invalid text for double: '" + s + "'");
        };
    }

    private static byte[] decodeBase64(String s) throws DecodingException {
        // The standard decoder rejects whitespace and the URL-safe alphabet, but not missing padding
        if (s.length() % 4 != 0) {
            throw new DecodingException("Base64 data must be padded");
        }
        try {
            return Base64.getDecoder().decode(s);
        } catch (IllegalArgumentException e) {
            throw new DecodingException("Invalid base64 data", e);
        }
    }

    private List<Value> decodeList(JsonNode node) throws DecodingException {
        if (!(node instanceof JsonNode.JsonArray(List<JsonNode> elements))) {
            throw mismatch(node, ValueType.LIST);
        }
        if (elements.size() % 2 != 0) {
            throw new DecodingException("List must contain pairs of type and value");
        }
        List<Value> result = new ArrayList<>(elements.size() / 2);
        for (int i = 0; i < elements.size(); i += 2) {
            ValueType type = converter.decodeValueType(elements.get(i));
            result.add(decodeValue(elements.get(i + 1), type));
        }
        return result;
    }

    private Map<String, Value> decodeMap(JsonNode node) throws DecodingException {
        if (!(node instanceof JsonNode.JsonArray(List<JsonNode> elements))) {
            throw mismatch(node, ValueType.MAP);
        }
        if (elements.size() % 3 != 0) {
            throw new DecodingException("Map must contain triplets of key, type and value");
        }
        Map<String, Value> result = new LinkedHashMap<>();
        for (int i = 0; i < elements.size(); i += 3) {
            if (!(elements.get(i) instanceof JsonNode.JsonString(String key))) {
                throw new DecodingException("Map keys must be strings");
            }
            ValueType type = converter.decodeValueType(elements.get(i + 1));
            // The last entry for a key is used
            result.put(Names.normalize(key), decodeValue(elements.get(i + 2), type));
        }
        return result;
    }

    private static DecodingException mismatch(JsonNode node, ValueType type) {
        return new DecodingException("Invalid JSON " + node.typeName() + " for value type " + type);
    }

    // MARK: Fields

    private String keyName(JsonKey key) {
        JsonKeys k = converter.keys();
        return switch (key) {
            case MESSAGE_TYPE -> k.MESSAGE_TYPE();
            case PATH -> k.PATH();
            case VALUE -> k.VALUE();
            case VALUE_TYPE -> k.VALUE_TYPE();
            case TIME -> k.TIME();
            case SAMPLES -> k.SAMPLES();
            case COUNT -> k.COUNT();
            case DEPTH -> k.DEPTH();
            case END -> k.END();
            case ID -> k.ID();
            case CHILDREN -> k.CHILDREN();
        };
    }

    private static Path readPath(JsonNode node) throws DecodingException {
        return switch (node) {
            case JsonNode.JsonNull ignored -> new Path();
            case JsonNode.JsonString(String s) -> Path.of(s);
            case JsonNode.JsonArray array -> readPathComponents(array);
            default -> throw new DecodingException("Path must be an array of strings, found " + node.typeName());
        };
    }

    private static Path readPathComponents(JsonNode.JsonArray array) throws DecodingException {
        List<String> components = new ArrayList<>(array.elements().size());
        for (JsonNode element : array.elements()) {
            if (!(element instanceof JsonNode.JsonString(String s))) {
                throw new DecodingException("Path components must be strings, found " + element.typeName());
            }
            components.add(s);
        }
        return new Path(components);
    }

    private static @Nullable Instant readInstant(@Nullable JsonNode node, String name) throws DecodingException {
        if (node == null || node instanceof JsonNode.JsonNull) {
            return null;
        }
        if (!(node instanceof JsonNode.JsonNumber number)) {
            throw new DecodingException("Field '" + name + "' must be a number, found " + node.typeName());
        }
        double seconds = JsonNumbers.toDouble(number);
        // JSON has no infinity, so an infinite value is a number which is too large
        return Timestamp.fromUnixClamped(seconds);
    }

    private static @Nullable Long readInteger(@NotNull JsonNode node, String name) throws DecodingException {
        if (node instanceof JsonNode.JsonNull) {
            return null;
        }
        if (!(node instanceof JsonNode.JsonNumber number)) {
            throw new DecodingException("Field '" + name + "' must be a number, found " + node.typeName());
        }
        return JsonNumbers.toLong(number);
    }

    private static @Nullable Long readNonNegativeInteger(@NotNull JsonNode node, String name) throws DecodingException {
        Long value = readInteger(node, name);
        if (value != null && value < 0) {
            return 0L;
        }
        return value;
    }
}
