package de.dlr.soil.encoding.json;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.dlr.soil.encoding.DecodingException;

/**
 * A strict JSON parser (RFC 8259) producing a tree of {@link JsonNode}s.
 * <br>
 * The input must be valid UTF-8 and contain exactly one JSON value, optionally surrounded by whitespace.
 * Duplicate keys in objects are resolved by using the last occurrence.
 */
final class JsonParser {

    /** The maximum nesting depth of arrays and objects, to prevent stack overflows */
    static final int MAX_DEPTH = 256;

    private final String text;
    private int index = 0;
    private int depth = 0;

    private JsonParser(String text) {
        this.text = text;
    }

    /**
     * Parse UTF-8 encoded JSON data.
     * @param data The JSON data
     * @return The parsed value
     * @throws DecodingException if the data is not valid UTF-8 or JSON, or contains additional data after the value
     */
    static JsonNode parse(byte[] data) throws DecodingException {
        JsonParser parser = new JsonParser(decodeUtf8(data));
        parser.skipWhitespace();
        JsonNode node = parser.readValue();
        parser.skipWhitespace();
        if (parser.index != parser.text.length()) {
            throw parser.error("Unexpected data after JSON value");
        }
        return node;
    }

    private static String decodeUtf8(byte[] data) throws DecodingException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            CharBuffer chars = decoder.decode(ByteBuffer.wrap(data));
            return chars.toString();
        } catch (CharacterCodingException e) {
            throw new DecodingException("Invalid UTF-8 in JSON data", e);
        }
    }

    // MARK: Values

    private JsonNode readValue() {
        if (index >= text.length()) {
            throw error("Expected JSON value");
        }
        char c = text.charAt(index);
        return switch (c) {
            case '{' -> readObject();
            case '[' -> readArray();
            case '"' -> new JsonNode.JsonString(readString());
            case 't' -> { expectLiteral("true"); yield new JsonNode.JsonBoolean(true); }
            case 'f' -> { expectLiteral("false"); yield new JsonNode.JsonBoolean(false); }
            case 'n' -> { expectLiteral("null"); yield new JsonNode.JsonNull(); }
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) {
                    yield readNumber();
                }
                throw error("Unexpected character '" + c + "'");
            }
        };
    }

    private JsonNode readObject() {
        enterNested();
        index++; // '{'
        Map<String, JsonNode> fields = new LinkedHashMap<>();
        skipWhitespace();
        if (consume('}')) {
            leaveNested();
            return new JsonNode.JsonObject(fields);
        }
        while (true) {
            skipWhitespace();
            if (peek() != '"') {
                throw error("Expected field name");
            }
            String key = readString();
            skipWhitespace();
            expect(':');
            skipWhitespace();
            JsonNode value = readValue();
            // Remove first, so that the last occurrence also determines the order
            fields.remove(key);
            fields.put(key, value);
            skipWhitespace();
            if (consume(',')) {
                continue;
            }
            expect('}');
            leaveNested();
            return new JsonNode.JsonObject(fields);
        }
    }

    private JsonNode readArray() {
        enterNested();
        index++; // '['
        List<JsonNode> elements = new ArrayList<>();
        skipWhitespace();
        if (consume(']')) {
            leaveNested();
            return new JsonNode.JsonArray(elements);
        }
        while (true) {
            skipWhitespace();
            elements.add(readValue());
            skipWhitespace();
            if (consume(',')) {
                continue;
            }
            expect(']');
            leaveNested();
            return new JsonNode.JsonArray(elements);
        }
    }

    private void enterNested() {
        depth++;
        if (depth > MAX_DEPTH) {
            throw error("JSON nesting too deep");
        }
    }

    private void leaveNested() {
        depth--;
    }

    // MARK: Numbers

    private JsonNode readNumber() {
        int start = index;
        consume('-');
        if (consume('0')) {
            // No leading zeros allowed
        } else {
            readDigits();
        }
        if (consume('.')) {
            readDigits();
        }
        if (index < text.length() && (text.charAt(index) == 'e' || text.charAt(index) == 'E')) {
            index++;
            if (!consume('+')) {
                consume('-');
            }
            readDigits();
        }
        return new JsonNode.JsonNumber(text.substring(start, index));
    }

    private void readDigits() {
        int start = index;
        while (index < text.length() && isDigit(text.charAt(index))) {
            index++;
        }
        if (start == index) {
            throw error("Expected digit");
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    // MARK: Strings

    private String readString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = next();
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                readEscape(sb);
            } else if (c < 0x20) {
                throw error("Unescaped control character in string");
            } else {
                sb.append(c);
            }
        }
    }

    private void readEscape(StringBuilder sb) {
        char escape = next();
        switch (escape) {
            case '"' -> sb.append('"');
            case '\\' -> sb.append('\\');
            case '/' -> sb.append('/');
            case 'b' -> sb.append('\b');
            case 'f' -> sb.append('\f');
            case 'n' -> sb.append('\n');
            case 'r' -> sb.append('\r');
            case 't' -> sb.append('\t');
            case 'u' -> readUnicodeEscape(sb);
            default -> throw error("Invalid escape sequence '\\" + escape + "'");
        }
    }

    private void readUnicodeEscape(StringBuilder sb) {
        char first = readHex4();
        if (Character.isLowSurrogate(first)) {
            throw error("Unexpected low surrogate");
        }
        if (!Character.isHighSurrogate(first)) {
            sb.append(first);
            return;
        }
        if (next() != '\\' || next() != 'u') {
            throw error("Expected low surrogate after high surrogate");
        }
        char second = readHex4();
        if (!Character.isLowSurrogate(second)) {
            throw error("Invalid low surrogate");
        }
        sb.append(first).append(second);
    }

    private char readHex4() {
        int value = 0;
        for (int i = 0; i < 4; i++) {
            int digit = Character.digit(next(), 16);
            if (digit < 0) {
                throw error("Invalid unicode escape");
            }
            value = (value << 4) | digit;
        }
        return (char) value;
    }

    // MARK: Helpers

    private void skipWhitespace() {
        while (index < text.length()) {
            char c = text.charAt(index);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                return;
            }
            index++;
        }
    }

    private char peek() {
        if (index >= text.length()) {
            throw error("JSON data ended prematurely");
        }
        return text.charAt(index);
    }

    private char next() {
        char c = peek();
        index++;
        return c;
    }

    private boolean consume(char c) {
        if (index < text.length() && text.charAt(index) == c) {
            index++;
            return true;
        }
        return false;
    }

    private void expect(char c) {
        char n = next();
        if (n != c) {
            index--;
            throw error("Expected '" + c + "', found '" + n + "'");
        }
    }

    private void expectLiteral(String literal) {
        if (!text.startsWith(literal, index)) {
            throw error("Invalid literal");
        }
        index += literal.length();
    }

    private DecodingException error(String message) {
        return new DecodingException(message + " at index " + index);
    }
}
