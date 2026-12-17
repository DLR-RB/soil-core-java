package de.dlr.soil.encoding;

import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.data.Timestamp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static de.dlr.soil.utils.InstantAssertions.assertInstantClose;

/**
 * Tests derived from the JSON encoding specification (Docs/Encodings/JSON.md).
 */
class JsonSpecTests {

    private final JsonEncoding encoding = new JsonEncoding();

    private Message decode(String json) {
        return encoding.decode(json.getBytes(StandardCharsets.UTF_8));
    }

    private void assertRejected(String json) {
        assertThrows(DecodingException.class, () -> decode(json), json);
    }

    private Message roundTrip(Message message) {
        return encoding.decode(encoding.encode(message));
    }

    private static Value valueOf(Message message) {
        Sample sample = message.sample();
        assertNotNull(sample, "Message has no sample: " + message);
        return sample.value();
    }

    private static Instant t(double seconds) {
        return de.dlr.soil.data.Timestamp.fromUnix(seconds);
    }

    private static void assertTimeClose(Instant expected, Instant actual) {
        assertInstantClose(actual, expected, Duration.ofNanos(1000));
    }

    // MARK: Message type

    @Test
    void messageTypes() {
        assertEquals(MessageType.DATA, decode("{}").type());
        assertEquals(MessageType.DATA, decode("{\"message\":\"data\"}").type());
        assertEquals(MessageType.REQUEST, decode("{\"message\":\"read\"}").type());
        assertEquals(MessageType.DELETION_REQUEST, decode("{\"message\":\"delete\"}").type());
        assertEquals(MessageType.SUBSCRIPTION_INCLUSION, decode("{\"message\":\"include\"}").type());
        assertEquals(MessageType.SUBSCRIPTION_EXCLUSION, decode("{\"message\":\"exclude\"}").type());
        assertEquals(MessageType.SUBSCRIPTION_DELETION, decode("{\"message\":\"clear\"}").type());
    }

    @Test
    void unknownMessageTypeIsRejected() {
        assertRejected("{\"message\":\"write\"}");
        assertRejected("{\"message\":1}");
    }

    @Test
    void messageTypeCanAppearAnywhere() {
        Message m = decode("{\"path\":[\"a\"],\"depth\":2,\"message\":\"include\"}");
        assertEquals(MessageType.SUBSCRIPTION_INCLUSION, m.type());
        assertEquals(2L, m.depth());
    }

    // MARK: Path

    @Test
    void pathAsArrayOrString() {
        assertEquals(Path.of("path", "of", "data"), decode("{\"path\":[\"path\",\"of\",\"data\"]}").path());
        assertEquals(Path.of("single"), decode("{\"path\":\"single\"}").path());
        assertEquals(Path.of(), decode("{}").path());
    }

    @Test
    void pathWithNonStringIsRejected() {
        assertRejected("{\"path\":[1]}");
        assertRejected("{\"path\":{}}");
    }

    // MARK: Values without type

    @Test
    void untypedValues() {
        assertEquals(Value.nullValue(), valueOf(decode("{\"value\":null}")));
        assertEquals(Value.of(123.4), valueOf(decode("{\"value\":123.4}")));
        assertEquals(Value.of(123.0), valueOf(decode("{\"value\":123}")));
        assertEquals(Value.of("text"), valueOf(decode("{\"value\":\"text\"}")));
        assertEquals(Value.of(Path.of("a", "b")), valueOf(decode("{\"value\":[\"a\",\"b\"]}")));
    }

    @Test
    void booleansAreIntegers() {
        assertEquals(Value.of(1), valueOf(decode("{\"value\":true}")));
        assertEquals(Value.of(0), valueOf(decode("{\"value\":false}")));
        assertEquals(Value.of(1), valueOf(decode("{\"value\":true,\"type\":\"integer\"}")));
        assertRejected("{\"value\":true,\"type\":\"double\"}");
        assertRejected("{\"value\":true,\"type\":\"string\"}");
        assertRejected("{\"time\":true}");
        assertRejected("{\"count\":true}");
    }

    @Test
    void objectValueIsRejected() {
        assertRejected("{\"value\":{}}");
    }

    // MARK: Values with type

    @Test
    void typedValues() {
        assertEquals(Value.nullValue(), valueOf(decode("{\"type\":\"null\"}")));
        assertEquals(Value.nullValue(), valueOf(decode("{\"value\":null,\"type\":\"null\"}")));
        assertEquals(Value.of(123), valueOf(decode("{\"type\":\"integer\",\"value\":123}")));
        assertEquals(Value.of(1.5), valueOf(decode("{\"value\":1.5,\"type\":\"double\"}")));
        assertEquals(Value.of("x"), valueOf(decode("{\"value\":\"x\",\"type\":\"string\"}")));
        assertArrayEquals(new byte[]{1, 2, 3},
                valueOf(decode("{\"value\":\"AQID\",\"type\":\"data\"}")).as(byte[].class));
        assertEquals(Value.of(Path.of("a")), valueOf(decode("{\"value\":\"a\",\"type\":\"path\"}")));
        assertEquals(Value.of(Path.of("a", "b")), valueOf(decode("{\"value\":[\"a\",\"b\"],\"type\":\"path\"}")));
    }

    @Test
    void typeWithoutValue() {
        assertRejected("{\"type\":\"integer\"}");
        assertRejected("{\"type\":null,\"value\":1}");
        assertRejected("{\"type\":\"unknown\",\"value\":1}");
    }

    @Test
    void valueMismatchingTypeIsRejected() {
        assertRejected("{\"type\":\"null\",\"value\":1}");
        assertRejected("{\"type\":\"integer\",\"value\":\"1\"}");
        assertRejected("{\"type\":\"double\",\"value\":\"1.5\"}");
        assertRejected("{\"type\":\"string\",\"value\":1}");
        assertRejected("{\"type\":\"path\",\"value\":[1]}");
        assertRejected("{\"type\":\"list\",\"value\":[\"integer\"]}");
        assertRejected("{\"type\":\"map\",\"value\":[\"a\",\"integer\"]}");
    }

    @Test
    void nonFiniteDoubles() {
        assertTrue(Double.isNaN(valueOf(decode("{\"type\":\"double\",\"value\":\"nan\"}")).as(Double.class)));
        assertEquals(Double.POSITIVE_INFINITY, valueOf(decode("{\"type\":\"double\",\"value\":\"inf\"}")).as(Double.class));
        assertEquals(Double.NEGATIVE_INFINITY, valueOf(decode("{\"type\":\"double\",\"value\":\"-inf\"}")).as(Double.class));
        // Without type, the text is a string
        assertEquals(Value.of("nan"), valueOf(decode("{\"value\":\"nan\"}")));
        // Numbers too large for a double are decoded as infinity
        assertEquals(Double.POSITIVE_INFINITY, valueOf(decode("{\"value\":1e400}")).as(Double.class));
    }

    @Test
    void nonFiniteDoublesRoundTrip() {
        for (double d : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            Message original = Message.value(Value.of(d), Path.of("a"));
            String json = new String(encoding.encode(original), StandardCharsets.UTF_8);
            assertTrue(json.contains("\"type\":\"double\""), json);
            assertEquals(Value.of(d), valueOf(roundTrip(original)));
        }
        Message list = Message.value(Value.of(List.of(Value.of(Double.NaN))), Path.of());
        assertEquals(Value.of(List.of(Value.of(Double.NaN))), valueOf(roundTrip(list)));
    }

    // MARK: Integers

    @Test
    void integerParsing() {
        assertEquals(Value.of(3), valueOf(decode("{\"type\":\"integer\",\"value\":3.0}")));
        assertEquals(Value.of(100), valueOf(decode("{\"type\":\"integer\",\"value\":1e2}")));
        assertEquals(Value.of(-5), valueOf(decode("{\"type\":\"integer\",\"value\":-5}")));
        assertRejected("{\"type\":\"integer\",\"value\":3.5}");
        assertRejected("{\"type\":\"integer\",\"value\":1e-1}");
    }

    @Test
    void integersAreClamped() {
        assertEquals(Value.of(Long.MAX_VALUE), valueOf(decode("{\"type\":\"integer\",\"value\":99999999999999999999}")));
        assertEquals(Value.of(Long.MIN_VALUE), valueOf(decode("{\"type\":\"integer\",\"value\":-99999999999999999999}")));
        assertEquals(Value.of(Long.MAX_VALUE), valueOf(decode("{\"type\":\"integer\",\"value\":1e400}")));
        assertEquals(Long.MAX_VALUE, decode("{\"id\":1e30}").id());
        assertEquals(Long.MIN_VALUE, decode("{\"id\":-1e30}").id());
    }

    @Test
    void integerExtremesRoundTrip() {
        for (long l : new long[]{Long.MAX_VALUE, Long.MIN_VALUE, 0, -1}) {
            assertEquals(Value.of(l), valueOf(roundTrip(Message.value(Value.of(l), Path.of()))));
        }
    }

    // MARK: Count, depth, id

    @Test
    void negativeCountAndDepthAreZero() {
        Message m = decode("{\"count\":-3,\"depth\":-1}");
        assertEquals(0L, m.count());
        assertEquals(0L, m.depth());
    }

    @Test
    void idMayBeNegative() {
        assertEquals(-12L, decode("{\"id\":-12}").id());
    }

    @Test
    void largeCountDepthIdRoundTrip() {
        long large = 5_000_000_000L;
        Message original = new Message(MessageType.REQUEST, Path.of("a"), SampleTree.empty(),
                null, large, large, null, -large);
        Message decoded = roundTrip(original);
        assertEquals(large, decoded.count());
        assertEquals(large, decoded.depth());
        assertEquals(-large, decoded.id());
    }

    @Test
    void fieldsAreDecodedForAllMessageTypes() {
        Message m = decode("{\"message\":\"delete\",\"id\":5,\"count\":2,\"time\":1,\"end\":2,\"depth\":3}");
        assertEquals(5L, m.id());
        assertEquals(2L, m.count());
        assertEquals(3L, m.depth());
        assertTimeClose(t(1), m.time());
        assertTimeClose(t(2), m.end());
    }

    // MARK: Time

    @Test
    void messageTimeWithoutValue() {
        Message m = decode("{\"time\":123456789.012}");
        assertTimeClose(t(123456789.012), m.time());
        assertTrue(m.tree().isEmpty());
    }

    @Test
    void timeOfValue() {
        Message m = decode("{\"value\":1,\"time\":10}");
        assertNull(m.time());
        assertTimeClose(t(10), m.sample().timestamp());
    }

    @Test
    void messageTimeWithSamples() {
        Message m = decode("""
                {
                    "path": ["a"],
                    "time": 123456789.012,
                    "samples": [
                        {
                            "value": 1,
                            "type": "integer",
                            "time": 123456788.0
                        }
                    ]
                }
                """);
        assertTimeClose(t(123456789.012), m.time());
        assertEquals(1, m.samples().size());
        assertEquals(Value.of(1), m.samples().getFirst().value());
        assertTimeClose(t(123456788.0), m.samples().getFirst().timestamp());

        Message decoded = roundTrip(m);
        assertTimeClose(m.time(), decoded.time());
        assertEquals(m.samples(), decoded.samples());
    }

    @Test
    void missingTimeStaysNull() {
        Message m = decode("{\"samples\":[{\"value\":1},{\"value\":2,\"time\":5}]}");
        assertEquals(2, m.samples().size());
        assertNull(m.samples().getFirst().timestamp());
        assertNull(decode("{\"value\":1}").sample().timestamp());
    }

    @Test
    void samplesWithoutTimestampRoundTrip() {
        SampleTree tree = new SampleTree(List.of(new Sample(Value.of(1))),
                Map.of("b", new SampleTree(Value.of(2))));
        Message decoded = roundTrip(Message.tree(tree, Path.of("a")));
        assertNull(decoded.sample().timestamp());
        assertNull(decoded.children().get("b").samples().getFirst().timestamp());
    }

    @Test
    void nonNumericTimeIsRejected() {
        assertRejected("{\"time\":\"10\"}");
        assertRejected("{\"end\":[1]}");
    }

    @Test
    void timesOutOfRangeAreClamped() {
        Instant latest = Timestamp.withPrecision(Instant.MAX);
        for (String huge : new String[]{"1e20", "1e400"}) {
            Message m = decode("{\"message\":\"read\",\"time\":-" + huge + ",\"end\":" + huge + "}");
            assertEquals(Instant.MIN, m.time());
            assertEquals(latest, m.end());
        }
        assertEquals(latest, decode("{\"value\":1,\"time\":1e400}").sample().timestamp());
    }

    // MARK: Samples

    @Test
    void samplesWithoutValueOrTypeAreIgnored() {
        Message m = decode("{\"samples\":[{\"time\":5},{\"type\":\"null\",\"time\":6},{\"value\":3,\"other\":1}]}");
        assertEquals(2, m.samples().size());
        assertEquals(Value.nullValue(), m.samples().get(0).value());
        assertEquals(Value.of(3.0), m.samples().get(1).value());
    }

    @Test
    void valueAndSamplesFormsAreEquivalent() {
        Message a = decode("""
                {
                    "path": ["my", "value"],
                    "value": 123,
                    "type": "integer",
                    "time": 123456789.012
                }
                """);
        Message b = decode("""
                {
                    "path": ["my", "value"],
                    "samples": [
                        {
                            "value": 123,
                            "type": "integer",
                            "time": 123456789.012
                        }
                    ]
                }
                """);
        assertEquals(a.tree(), b.tree());
        assertNull(a.time());
        assertNull(b.time());
    }

    @Test
    void valueAndSamplesAreCombined() {
        Message m = decode("{\"value\":1,\"samples\":[{\"value\":2,\"time\":5}]}");
        assertEquals(2, m.samples().size());
    }

    @Test
    void nonObjectSampleIsRejected() {
        assertRejected("{\"samples\":[1]}");
        assertRejected("{\"samples\":{}}");
    }

    // MARK: Children

    @Test
    void roverExample() {
        Message m = decode("""
                {
                    "path": ["rover"],
                    "children": {
                        "position": {
                            "children": {
                                "x": {
                                    "value": 12.3,
                                    "children": {
                                        "target": {
                                            "value": 15.0
                                        }
                                    }
                                },
                                "y": {
                                    "value": 23.4
                                }
                            }
                        },
                        "velocity": {
                            "children": {
                                "x": {
                                    "value": 34.5
                                },
                                "y": {
                                    "value": 45.6
                                }
                            }
                        }
                    }
                }
                """);
        assertEquals(Path.of("rover"), m.path());
        SampleTree tree = m.tree();
        assertTrue(tree.samples().isEmpty());
        assertEquals(Value.of(12.3), tree.existingTree(Path.of("position", "x")).newestValue());
        assertEquals(Value.of(15.0), tree.existingTree(Path.of("position", "x", "target")).newestValue());
        assertEquals(Value.of(23.4), tree.existingTree(Path.of("position", "y")).newestValue());
        assertEquals(Value.of(34.5), tree.existingTree(Path.of("velocity", "x")).newestValue());
        assertEquals(Value.of(45.6), tree.existingTree(Path.of("velocity", "y")).newestValue());
        assertTrue(tree.getChild("position").samples().isEmpty());
        assertEquals(5, tree.numberOfNodesWithSamples());

        assertEquals(m.tree(), roundTrip(m).tree());
    }

    @Test
    void timeWithoutValueIsIgnoredInChildren() {
        Message m = decode("{\"children\":{\"a\":{\"time\":5,\"path\":[\"x\"]}}}");
        assertTrue(m.tree().getChild("a").samples().isEmpty());
        assertNull(m.time());
    }

    @Test
    void childrenMustBeObjects() {
        assertRejected("{\"children\":[]}");
        assertRejected("{\"children\":{\"a\":1}}");
    }

    // MARK: List and map

    @Test
    void listExample() {
        Message m = decode("""
                {
                    "type": "list",
                    "value": [
                        "integer", 123,
                        "path", ["a", "b"]
                    ]
                }
                """);
        assertEquals(Value.of(List.of(Value.of(123), Value.of(Path.of("a", "b")))), valueOf(m));
        assertEquals(Value.of(List.of(Value.nullValue())), valueOf(decode("{\"type\":\"list\",\"value\":[\"null\",null]}")));
    }

    @Test
    void mapExample() {
        Message m = decode("""
                {
                    "type": "map",
                    "value": [
                        "abc", "integer", 123,
                        "def", "string", "something"
                    ]
                }
                """);
        assertEquals(Value.of(Map.of("abc", Value.of(123), "def", Value.of("something"))), valueOf(m));
        // Last entry wins
        assertEquals(Value.of(Map.of("a", Value.of(2))),
                valueOf(decode("{\"type\":\"map\",\"value\":[\"a\",\"integer\",1,\"a\",\"integer\",2]}")));
    }

    @Test
    void nestedListAndMapRoundTrip() {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put("na\"me", Value.of(List.of(Value.of(1), Value.nullValue(), Value.of("x\u0001"))));
        map.put("d", Value.of(new byte[]{1, 2, 3}));
        map.put("inf", Value.of(Double.NEGATIVE_INFINITY));
        Value value = Value.of(List.of(Value.of(map), Value.of(Path.of("p")), Value.of(2.5)));
        assertEquals(value, valueOf(roundTrip(Message.value(value, Path.of("a")))));
    }

    // MARK: Data

    @Test
    void dataMustBePaddedStandardBase64() {
        assertArrayEquals(new byte[]{1, 2}, valueOf(decode("{\"type\":\"data\",\"value\":\"AQI=\"}")).as(byte[].class));
        assertRejected("{\"type\":\"data\",\"value\":\"AQI\"}");
        assertRejected("{\"type\":\"data\",\"value\":\"A QI=\"}");
        assertRejected("{\"type\":\"data\",\"value\":\"-_8=\"}");
    }

    // MARK: Decoding rules

    @Test
    void unknownFieldsAreIgnored() {
        Message m = decode("{\"unknown\":{\"a\":[1,2,{\"b\":\"]}\"}]},\"value\":1,\"x\":null}");
        assertEquals(Value.of(1.0), valueOf(m));
        assertEquals(1, decode("{\"samples\":[{\"value\":1,\"x\":\"y\"}]}").samples().size());
    }

    @Test
    void dataFieldsInOtherMessagesAreIgnored() {
        Message m = decode("{\"message\":\"read\",\"path\":[\"a\"]}");
        assertTrue(m.tree().isEmpty());
    }

    @Test
    void duplicateFieldsUseLastOccurrence() {
        Message m = decode("{\"path\":[\"a\"],\"path\":[\"b\"],\"samples\":[{\"value\":1}],\"samples\":[{\"value\":2}]}");
        assertEquals(Path.of("b"), m.path());
        assertEquals(1, m.samples().size());
        assertEquals(Value.of(2.0), m.samples().getFirst().value());
        Message children = decode("{\"children\":{\"a\":{\"value\":1},\"a\":{\"value\":2}}}");
        assertEquals(Value.of(2.0), children.tree().getChild("a").newestValue());
    }

    @Test
    void unicodeStrings() {
        String text = "Grüße 🌍 \u0001 \"q\" \\ /";
        Message original = Message.value(Value.of(text), Path.of("ä", "🌍"));
        Message decoded = roundTrip(original);
        assertEquals(Value.of(text), valueOf(decoded));
        assertEquals(Path.of("ä", "🌍"), decoded.path());
        assertEquals(Value.of("ä🌍"), valueOf(decode("{\"value\":\"ä🌍\"}")));
        assertEquals(Value.of("ä🌍"), valueOf(decode("{\"value\":\"\\u00e4\\ud83c\\udf0d\"}")));
    }

    @Test
    void encodedOutputIsValidJsonForControlCharacters() {
        Message original = Message.value(Value.of("\b\f\u0000\u001f"), Path.of("\u0002"));
        String json = new String(encoding.encode(original), StandardCharsets.UTF_8);
        for (char c : json.toCharArray()) {
            assertTrue(c >= 0x20, "Unescaped control character in " + json);
        }
        assertEquals(original.tree(), roundTrip(original).tree());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "[]",
            "null",
            "\"text\"",
            "{} {}",
            "{} x",
            "{\"value\":1 \"path\":[]}",
            "{,\"value\":1}",
            "{\"value\":1,}",
            "{\"path\":[,\"a\"]}",
            "{\"path\":[\"a\",]}",
            "{\"path\":[\"a\" \"b\"]}",
            "{\"value\":01}",
            "{\"value\":1.}",
            "{\"value\":.5}",
            "{\"value\":+1}",
            "{\"value\":NaN}",
            "{\"value\":tru}",
            "{\"value\":\"abc}",
            "{\"value\":\"\\x\"}",
            "{\"value\":\"\\ud800\"}",
            "{'value':1}",
            "{\"value\":1",
            "{\"a\":[}",
            "{\"a\":\"]\"",
    })
    void malformedJsonIsRejected(String json) {
        assertRejected(json);
    }

    @Test
    void invalidUtf8IsRejected() {
        byte[] data = {'{', '"', 'v', 'a', 'l', 'u', 'e', '"', ':', '"', (byte) 0xC3, '"', '}'};
        assertThrows(DecodingException.class, () -> encoding.decode(data));
    }

    @Test
    void controlCharacterInStringIsRejected() {
        assertRejected("{\"value\":\"a\nb\"}");
    }

    @Test
    void deeplyNestedInputIsRejected() {
        String nested = "{\"x\":" + "[".repeat(100_000) + "]".repeat(100_000) + "}";
        assertRejected(nested);
    }

    @Test
    void testNullIsNotAPathValue() {
        JsonEncoding encoding = new JsonEncoding();
        byte[] message = "{\"type\":\"path\",\"value\":null}".getBytes(StandardCharsets.UTF_8);
        assertThrows(DecodingException.class, () -> encoding.decode(message));
        byte[] content = "null".getBytes(StandardCharsets.UTF_8);
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(content, ValueType.PATH));
    }
}
