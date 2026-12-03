package de.dlr.soil.encoding;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the value encodings, as specified in JSON.md and Compact JSON.md ("Value encoding").
 */
class JsonValueEncodingTests {

    private final JsonEncoding json = new JsonEncoding();
    private final CompactJsonEncoding compact = new CompactJsonEncoding();

    private static String text(byte[] data) {
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static List<Value> specValues() {
        return List.of(
                Value.nullValue(),
                Value.of(5),
                Value.of(1.5),
                Value.of(Double.NaN),
                Value.of("x"),
                Value.of(new byte[]{1, 2, 3}),
                Value.of(Path.of("a", "b")),
                Value.of(List.of(Value.of(1), Value.of("x"))),
                Value.of(Map.of("a", Value.of(1))));
    }

    @Test
    void taggedValuesFromSpecification() {
        List<String> expected = List.of(
                "[\"null\",null]",
                "[\"integer\",5]",
                "[\"double\",1.5]",
                "[\"double\",\"nan\"]",
                "[\"string\",\"x\"]",
                "[\"data\",\"AQID\"]",
                "[\"path\",[\"a\",\"b\"]]",
                "[\"list\",[\"integer\",1,\"string\",\"x\"]]",
                "[\"map\",[\"a\",\"integer\",1]]");
        List<Value> values = specValues();
        for (int i = 0; i < values.size(); i++) {
            assertEquals(expected.get(i), text(json.encodeValue(values.get(i))));
            assertEquals(values.get(i), json.decodeValue(bytes(expected.get(i))));
        }
    }

    @Test
    void compactTaggedValues() {
        assertEquals("[1,5]", text(compact.encodeValue(Value.of(5))));
        assertEquals("[6,[1,1,3,\"x\"]]", text(compact.encodeValue(Value.of(List.of(Value.of(1), Value.of("x"))))));
        assertEquals(Value.of(5), compact.decodeValue(bytes("[1,5]")));
        assertEquals(Value.of(List.of(Value.of(1), Value.of("x"))), compact.decodeValue(bytes("[6,[1,1,3,\"x\"]]")));
        assertThrows(DecodingException.class, () -> compact.decodeValue(bytes("[\"integer\",5]")));
    }

    @Test
    void taggedValuesRoundTrip() {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put("k", Value.of(List.of(Value.of(Double.POSITIVE_INFINITY), Value.nullValue())));
        List<Value> values = new java.util.ArrayList<>(specValues());
        values.add(Value.of(map));
        values.add(Value.of(Long.MIN_VALUE));
        values.add(Value.of(Path.of()));
        for (Value value : values) {
            assertEquals(value, json.decodeValue(json.encodeValue(value)));
            assertEquals(value, compact.decodeValue(compact.encodeValue(value)));
        }
    }

    @Test
    void invalidTaggedValuesAreRejected() {
        for (String invalid : List.of("[]", "[\"integer\"]", "[\"integer\",1,2]", "[\"integer\",1] x",
                "{\"integer\":1}", "[\"unknown\",1]", "[\"integer\",\"1\"]", "[\"null\",1]", "5")) {
            assertThrows(DecodingException.class, () -> json.decodeValue(bytes(invalid)), invalid);
        }
    }

    @Test
    void valueContent() {
        assertEquals("5", text(json.encodeValueContent(Value.of(5))));
        assertEquals("\"AQID\"", text(json.encodeValueContent(Value.of(new byte[]{1, 2, 3}))));
        assertEquals("[\"integer\",1,\"string\",\"x\"]",
                text(json.encodeValueContent(Value.of(List.of(Value.of(1), Value.of("x"))))));
        assertEquals("[1,1,3,\"x\"]",
                text(compact.encodeValueContent(Value.of(List.of(Value.of(1), Value.of("x"))))));
        assertEquals("\"nan\"", text(json.encodeValueContent(Value.of(Double.NaN))));
    }

    @Test
    void valueContentIsDecodedAsGivenType() {
        assertTrue(Double.isNaN(json.decodeValueContent(bytes("\"nan\""), ValueType.DOUBLE).as(Double.class)));
        assertEquals(Value.of(Path.of("a")), json.decodeValueContent(bytes("\"a\""), ValueType.PATH));
        assertEquals(Value.of("a"), json.decodeValueContent(bytes("\"a\""), ValueType.STRING));
        assertEquals(Value.of(5), json.decodeValueContent(bytes("5"), ValueType.INTEGER));
        assertEquals(Value.of(5.0), json.decodeValueContent(bytes("5"), ValueType.DOUBLE));
        assertEquals(Value.of(1), json.decodeValueContent(bytes("true"), ValueType.INTEGER));
        assertEquals(Value.nullValue(), json.decodeValueContent(bytes("null"), ValueType.NULL));
        assertThrows(DecodingException.class, () -> json.decodeValueContent(bytes("5 6"), ValueType.INTEGER));
        assertThrows(DecodingException.class, () -> json.decodeValueContent(bytes("\"5\""), ValueType.INTEGER));
        assertThrows(DecodingException.class, () -> json.decodeValueContent(bytes("1.5"), ValueType.INTEGER));
    }
}
