package de.dlr.soil.encoding;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests derived from the compact JSON encoding specification (Docs/Encodings/Compact JSON.md).
 */
class CompactJsonSpecTests {

    private final CompactJsonEncoding encoding = new CompactJsonEncoding();

    private Message decode(String json) {
        return encoding.decode(json.getBytes(StandardCharsets.UTF_8));
    }

    private void assertRejected(String json) {
        assertThrows(DecodingException.class, () -> decode(json), json);
    }

    private static Value valueOf(Message message) {
        assertNotNull(message.sample(), "Message has no sample: " + message);
        return message.sample().value();
    }

    @Test
    void fieldNames() {
        Message m = decode("{\"m\":1,\"p\":[\"a\"],\"t\":1,\"e\":2,\"c\":3,\"d\":4,\"i\":-5}");
        assertEquals(MessageType.REQUEST, m.type());
        assertEquals(Path.of("a"), m.path());
        assertNotNull(m.time());
        assertNotNull(m.end());
        assertEquals(3L, m.count());
        assertEquals(4L, m.depth());
        assertEquals(-5L, m.id());

        Message data = decode("{\"v\":1,\"h\":1,\"s\":[{\"v\":2,\"h\":1,\"t\":3}],\"n\":{\"x\":{\"v\":\"y\"}}}");
        assertEquals(2, data.samples().size());
        assertEquals(Value.of("y"), data.tree().getChild("x").newestValue());
    }

    @Test
    void fullFieldNamesAreIgnored() {
        Message m = decode("{\"message\":\"read\",\"path\":[\"a\"],\"value\":1}");
        assertEquals(MessageType.DATA, m.type());
        assertEquals(Path.of(), m.path());
        assertTrue(m.tree().isEmpty());
    }

    @Test
    void messageTypeCodes() {
        MessageType[] types = {MessageType.DATA, MessageType.REQUEST, MessageType.DELETION_REQUEST,
                MessageType.SUBSCRIPTION_INCLUSION, MessageType.SUBSCRIPTION_EXCLUSION, MessageType.SUBSCRIPTION_DELETION};
        for (int i = 0; i < types.length; i++) {
            assertEquals(types[i], decode("{\"m\":" + i + "}").type());
        }
        assertRejected("{\"m\":6}");
        assertRejected("{\"m\":-1}");
        assertRejected("{\"m\":\"read\"}");
    }

    @Test
    void valueTypeCodes() {
        assertEquals(Value.nullValue(), valueOf(decode("{\"h\":0}")));
        assertEquals(Value.of(5), valueOf(decode("{\"h\":1,\"v\":5}")));
        assertEquals(Value.of(5.0), valueOf(decode("{\"h\":2,\"v\":5}")));
        assertEquals(Value.of("5"), valueOf(decode("{\"h\":3,\"v\":\"5\"}")));
        assertArrayEquals(new byte[]{1, 2, 3}, valueOf(decode("{\"h\":4,\"v\":\"AQID\"}")).as(byte[].class));
        assertEquals(Value.of(Path.of("a")), valueOf(decode("{\"h\":5,\"v\":\"a\"}")));
        assertEquals(Value.of(List.of(Value.of(1))), valueOf(decode("{\"h\":6,\"v\":[1,1]}")));
        assertEquals(Value.of(Map.of("k", Value.of(1))), valueOf(decode("{\"h\":7,\"v\":[\"k\",1,1]}")));
        assertRejected("{\"h\":8,\"v\":1}");
        assertRejected("{\"h\":\"integer\",\"v\":1}");
        assertRejected("{\"h\":6,\"v\":[\"integer\",1]}");
    }

    @Test
    void listExample() {
        Message m = decode("""
                {
                    "p": ["a"],
                    "h": 6,
                    "v": [1, 123, 2, "nan", 5, ["a", "b"]]
                }
                """);
        assertEquals(Path.of("a"), m.path());
        List<Value> list = valueOf(m).as(List.class);
        assertNotNull(list);
        assertEquals(3, list.size());
        assertEquals(Value.of(123), list.get(0));
        assertTrue(Double.isNaN(list.get(1).as(Double.class)));
        assertEquals(Value.of(Path.of("a", "b")), list.get(2));

        Message decoded = encoding.decode(encoding.encode(m));
        assertEquals(valueOf(m), valueOf(decoded));
    }

    @Test
    void encoderUsesCompactNames() {
        Message original = new Message(MessageType.REQUEST, Path.of("a"), de.dlr.soil.data.SampleTree.empty(),
                null, 1L, 2L, null, 3L);
        String json = new String(encoding.encode(original), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"m\":1"), json);
        assertTrue(json.contains("\"p\":[\"a\"]"), json);
        assertTrue(json.contains("\"c\":1"), json);
        assertTrue(json.contains("\"d\":2"), json);
        assertTrue(json.contains("\"i\":3"), json);

        String data = new String(encoding.encode(Message.value(Value.of(5), Path.of())), StandardCharsets.UTF_8);
        assertTrue(data.contains("\"h\":1"), data);
        assertTrue(data.contains("\"v\":5"), data);
        assertFalse(data.contains("\"m\""), data);
    }
}
