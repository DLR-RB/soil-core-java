package de.dlr.soil.encoding;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

        import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import de.dlr.soil.data.*;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

class CompactJsonTest {

    private CompactJsonEncoding jsonEncoding;

    @BeforeEach
    void setUp() {
        jsonEncoding = new CompactJsonEncoding();
    }

    void assertMessagesAlmostEqual(Message expected, Message actual) {
        assertMessagesAlmostEqual(expected, actual, Duration.ofMillis(1));
    }
    /**
     * Compare two Message objects for test equality.
     * Allows small differences in Instant fields (time, end, and sample timestamps).
     *
     * @param expected the expected Message
     * @param actual   the actual Message
     * @param tolerance the allowed duration difference for Instants
     */
    void assertMessagesAlmostEqual(Message expected, Message actual, Duration tolerance) {
        assertNotNull(expected);
        assertNotNull(actual);
        if (expected == actual) {
            return;
        }
        // Compare type
        assertEquals(expected.type(), actual.type());

        // Compare path
        assertEquals(expected.path(), actual.path());
        assertTreesAlmostEqual(expected.tree(), actual.tree(), tolerance);

        // Compare time and end
        assertInstantsAlmostEqual(expected.time(), actual.time(), tolerance);
        assertInstantsAlmostEqual(expected.end(), actual.end(), tolerance);

        // Compare count and depth
        assertEquals(expected.count(), actual.count());
        assertEquals(expected.depth(), actual.depth());

        // Compare id
        assertEquals(expected.id(), actual.id());
    }

    private static void assertTreesAlmostEqual(SampleTree expected, SampleTree actual, Duration tolerance) {
        // Compare samples
        List<Sample> expectedSamples = expected.samples();
        List<Sample> actualSamples = actual.samples();
        assertEquals(expectedSamples.size(), actualSamples.size());

        for (int i = 0; i < expectedSamples.size(); i++) {
            Sample s1 = expectedSamples.get(i);
            Sample s2 = actualSamples.get(i);
            assertValuesEqual(s1.value() , s2.value(), 0.0001);
            assertInstantsAlmostEqual(s1.timestamp(), s2.timestamp(), tolerance);
        }

        // Compare children
        assertChildrenAlmostEqual(expected.children, actual.children, tolerance);
    }

    private static void assertChildrenAlmostEqual(Map<String, SampleTree> expected, Map<String, SampleTree> actual, Duration tolerance) {
        assertEquals(expected.size(), actual.size());

        for (Map.Entry<String, SampleTree> entry : expected.entrySet()) {
            String key = entry.getKey();

            assertTrue(actual.containsKey(key));

            SampleTree v1 = entry.getValue();
            SampleTree v2 = actual.get(key);

            assertTreesAlmostEqual(v1, v2, tolerance);
        }
    }

    private static void assertInstantsAlmostEqual(Instant i1, Instant i2, Duration tolerance) {
        if (i1 == null && i2 == null) {
            return;
        }
        assertNotNull(i1);
        assertNotNull(i2);
        if (i1 == i2) {
            return;
        }
        Duration diff = Duration.between(i1, i2).abs();
        if (tolerance.minus(diff).isNegative()) { // diff <= tolerance
            fail(i1.toString() + " != " + i2.toString());
        }
    }

    private static void assertValuesEqual(Value v1, Value v2, double tolerance) {
        assertNotNull(v1);
        assertNotNull(v2);
        if (v1 == v2) {
            return;
        };
        if (v1.getClass() != v2.getClass()) {
            fail(v1.toString() + " != " + v2.toString());
        }

        switch (v1) {
            case Value.NullValue ignored: return;
            case Value.IntegerValue iv:
                assertEquals(iv.value(), ((Value.IntegerValue) v2).value());
                return;
            case Value.DoubleValue dv:
                assertEquals(dv.value(), ((Value.DoubleValue) v2).value(), tolerance);
                return;
            case Value.StringValue sv: assertEquals(sv.value(), ((Value.StringValue) v2).value());
                return;
            case Value.DataValue dv: assertArrayEquals(dv.value(), ((Value.DataValue) v2).value());
                return;
            case Value.PathValue pv: assertEquals(pv.value(), ((Value.PathValue) v2).value());
                return;
            case Value.ListValue lv: assertEquals(lv.value(), ((Value.ListValue) v2).value());
                return;
            case Value.MapValue mv: assertEquals(mv.value(), ((Value.MapValue) v2).value());
                return;
        }
    }

    @Test
    void testEncodeDecodeWithNullValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("tmp", "null.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.NullValue(), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithIntegerValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/int.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.IntegerValue(123), Instant.now())),
                        Map.of()),
                null,
                10L,
                5L,
                Instant.now().plusSeconds(60),
                1L
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithDoubleValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/double.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.DoubleValue(2.718), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithStringValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/string.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.StringValue("sample"), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithDataValue() throws IOException {
        byte[] data = {1, 2, 3, 4, 5};
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/data.txt"),
                new SampleTree(
                        List.of(new Sample(Value.of(new byte[]{9, 8, 7}), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertMessagesAlmostEqual(original, decoded);

        // Ensure defensive copy works
        data[0] = 99;
        Value.DataValue messageValue = ((Value.DataValue) decoded.tree().samples().getFirst().value());
        assertNotEquals(data[0], messageValue.value()[0]);
    }

    @Test
    void testEncodeDecodeWithPathValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/msg.txt"),
                new SampleTree(
                        List.of(new Sample(Value.of(Path.of("/tmp/sample")), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithListValue() throws IllegalArgumentException {
        List<Value> values = List.of(
                Value.of(123),
                Value.of(3.14),
                Value.of("Some"),
                Value.of(Path.of("a", "b"))
        );
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/string.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.ListValue(values), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithMapValue() throws IllegalArgumentException {
        Map<String, Value> values = Map.of(
                "a", Value.of(123),
                "b", Value.of(3.14),
                "c", Value.of("Some"),
                "d", Value.of(Path.of("a", "b"))
        );
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/string.txt"),
                new SampleTree(
                        List.of(new Sample(new Value.MapValue(values), Instant.now())),
                        Map.of()),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeEmptySamplesAndNulls() throws IOException {
        Message original = new Message(
                MessageType.REQUEST,
                Path.of("/tmp/request.txt"),
                SampleTree.empty(),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        assertEquals(original, decoded);
        assertTrue(decoded.samples().isEmpty());
    }

    @Test
    void testDecodeInvalidDataThrowsIOException() {
        byte[] invalid = "invalid".getBytes();
        assertThrows(DecodingException.class, () -> jsonEncoding.decode(invalid));
    }

    @Test
    void testEncodeNullMessageThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> jsonEncoding.encode(null));
    }

    @Test
    void testEncodeChildren() throws IOException {
        SampleTree childTree = new SampleTree(Value.of(3.14), Instant.now());
        Message original = new Message(
                MessageType.DATA,
                Path.of("some"),
                new SampleTree(
                        List.of(new Sample(Value.of(123), Instant.now())),
                        Map.of("child", childTree)
                ),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeChildPathWithSpecialCharacters() throws IOException {
        SampleTree childTree = new SampleTree(Value.of(3.14), Instant.now());
        Message original = new Message(
                MessageType.DATA,
                Path.of("some"),
                new SampleTree(
                        List.of(new Sample(Value.of(123), Instant.now())),
                        Map.of("\"$'{:", childTree)
                ),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeEmptyChild() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("some"),
                new SampleTree(
                        List.of(new Sample(Value.of(123), Instant.now())),
                        Map.of("child", SampleTree.empty())
                ),
                null,
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testMessageWithAllFields() throws IOException {
        String raw = """
            {
            "m": 0,
            "p": ["some", "path"],
            "t": 123.0,
            "s": [
                {
                    "v": 111.0,
                    "t": 222.0
                },
                {
                    "v": 222,
                    "h": 1,
                    "t": 333.0
                }
            ],
            "n": {
                "child": {
                    "v": "333",
                    "t": 444
                },
                "other": {
                    "s": [
                        {
                            "v": "Qmxh",
                            "h": 4,
                            "t": 555.0
                        },
                        {
                            "v": ["link", "there"],
                            "t": 666.0
                        },
                        {
                            "v": null,
                            "t": 777.0
                        }
                    ]
                }
            },
            "c": 234,
            "d": 345,
            "e": 456.0,
            "i": 567
        }
        """;

        Message original = new Message(
                MessageType.DATA,
                Path.of("some", "path"),
                new SampleTree(
                        List.of(new Sample(Value.of(111.0), Timestamp.fromUnix(222.0)),
                                new Sample(Value.of(222), Timestamp.fromUnix(333.0))),
                        Map.of("child", new SampleTree(
                                new Sample(Value.of("333"), Timestamp.fromUnix(444))
                        ), "other", new SampleTree(
                                List.of(
                                        new Sample(Value.of("Bla".getBytes(StandardCharsets.UTF_8)), Timestamp.fromUnix(555)),
                                        new Sample(Value.ofPath("link", "there"), Timestamp.fromUnix(666.0)),
                                        new Sample(Value.nullValue(), Timestamp.fromUnix(777.0))
                                )
                        ))
                ),
                Instant.ofEpochSecond(123),
                234L,
                345L,
                Instant.ofEpochSecond(456),
                567L
        );
        final byte[] encoded = raw.getBytes(StandardCharsets.UTF_8);
        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);

        byte[] encodedOriginal = jsonEncoding.encode(original);
        Message decodedOriginal = jsonEncoding.decode(encodedOriginal);
        assertMessagesAlmostEqual(original, decodedOriginal);
    }


    @Test
    void testJsonCharactersInStrings() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("}\"a,b,\""),
                new SampleTree(Value.of("\"")),
                null, null, null, null, null);

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);
        assertMessagesAlmostEqual(original, decoded);
    }

    @Test
    void testEscapedBackslash() throws IOException {
        String raw = """
            {"m":1,"p":["a\\/b"],"i":4,"e":1784898699.0234923,"d":0,"c":1}
        """;

        byte[] encoded = raw.getBytes(StandardCharsets.UTF_8);
        Message decoded = jsonEncoding.decode(encoded);
        assertEquals(decoded.path(), Path.of("a/b"));
    }
}
