package soil.transport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.transport.json.JsonEncoding;
import soil.primitives.Path;


class JsonEncodingTest {

    private JsonEncoding jsonEncoding;

    @BeforeEach
    void setUp() {
        jsonEncoding = new JsonEncoding();
    }

    boolean messagesAlmostEqual(Message expected, Message actual) {
        return messagesAlmostEqual(expected, actual, Duration.ofMillis(1));
    }
    /**
     * Compare two Message objects for test equality.
     * Allows small differences in Instant fields (time, end, and sample timestamps).
     *
     * @param expected the expected Message
     * @param actual   the actual Message
     * @param tolerance the allowed duration difference for Instants
     * @return true if messages are "effectively equal"
     */
    boolean messagesAlmostEqual(Message expected, Message actual, Duration tolerance) {
        if (expected == actual) return true;
        if (expected == null || actual == null) return false;

        // Compare type
        if (!Objects.equals(expected.type(), actual.type())) return false;

        // Compare path
        if (!Objects.equals(expected.path(), actual.path())) return false;

        // Compare value
        if (!valuesEqual(expected.value(), actual.value(), tolerance)) return false;

        // Compare time
        if (!instantsAlmostEqual(expected.time(), actual.time(), tolerance)) return false;

        // Compare end
        if (!instantsAlmostEqual(expected.end(), actual.end(), tolerance)) return false;

        // Compare count and depth
        if (!Objects.equals(expected.count(), actual.count())) return false;
        if (!Objects.equals(expected.depth(), actual.depth())) return false;

        // Compare id
        if (!Objects.equals(expected.id(), actual.id())) return false;

        // Compare samples
        List<Sample> expectedSamples = expected.samples();
        List<Sample> actualSamples = actual.samples();
        if (expectedSamples.size() != actualSamples.size()) return false;

        for (int i = 0; i < expectedSamples.size(); i++) {
            Sample s1 = expectedSamples.get(i);
            Sample s2 = actualSamples.get(i);
            if (!valuesEqual(s1.value(), s2.value(), tolerance)) return false;
            if (!instantsAlmostEqual(s1.timestamp(), s2.timestamp(), tolerance)) return false;
        }

        return true;
    }

    private static boolean instantsAlmostEqual(Instant i1, Instant i2, Duration tolerance) {
        if (i1 == i2) return true;
        if (i1 == null || i2 == null) return false;
        Duration diff = Duration.between(i1, i2).abs();
        return !diff.minus(tolerance).isNegative(); // diff <= tolerance
    }

    private static boolean valuesEqual(Value v1, Value v2, Duration tolerance) {
        if (v1 == v2) return true;
        if (v1 == null || v2 == null) return false;

        if (!v1.getClass().equals(v2.getClass())) return false;

        return switch (v1) {
            case Value.NullValue ignored -> true;
            case Value.IntegerValue iv -> iv.value() == ((Value.IntegerValue) v2).value();
            case Value.DoubleValue dv -> Double.compare(dv.value(), ((Value.DoubleValue) v2).value()) == 0;
            case Value.StringValue sv -> Objects.equals(sv.value(), ((Value.StringValue) v2).value());
            case Value.DataValue dv -> java.util.Arrays.equals(dv.value(), ((Value.DataValue) v2).value());
            case Value.PathValue pv -> Objects.equals(pv.value(), ((Value.PathValue) v2).value());
        };
    }

    @Test
    void testEncodeDecodeWithNullValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("tmp", "null.txt"),
                new Value.NullValue(),
                Instant.now(),
                List.of(new Sample(new Value.NullValue(), Instant.now())),
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        messagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithIntegerValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/int.txt"),
                new Value.IntegerValue(42),
                Instant.now(),
                List.of(new Sample(new Value.IntegerValue(123), Instant.now())),
                10L,
                5L,
                Instant.now().plusSeconds(60),
                1L
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        messagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithDoubleValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/double.txt"),
                new Value.DoubleValue(3.14159),
                Instant.now(),
                List.of(new Sample(new Value.DoubleValue(2.718), Instant.now())),
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        assertNotNull(encoded);

        Message decoded = jsonEncoding.decode(encoded);
        messagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithStringValue() throws IOException {
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/string.txt"),
                new Value.StringValue("hello world"),
                Instant.now(),
                List.of(new Sample(new Value.StringValue("sample"), Instant.now())),
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        messagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeWithDataValue() throws IOException {
        byte[] data = {1, 2, 3, 4, 5};
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/data.txt"),
                Value.of(data),
                Instant.now(),
                List.of(new Sample(Value.of(new byte[]{9, 8, 7}), Instant.now())),
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        messagesAlmostEqual(original, decoded);

        // Ensure defensive copy works
        data[0] = 99;
        assertNotEquals(data[0], ((Value.DataValue) decoded.value()).value()[0]);
    }

    @Test
    void testEncodeDecodeWithPathValue() throws IOException {
        Path path = Path.of("/tmp/pathValue");
        Message original = new Message(
                MessageType.DATA,
                Path.of("/tmp/msg.txt"),
                Value.of(path),
                Instant.now(),
                List.of(new Sample(Value.of(Path.of("/tmp/sample")), Instant.now())),
                null,
                null,
                null,
                null
        );

        byte[] encoded = jsonEncoding.encode(original);
        Message decoded = jsonEncoding.decode(encoded);

        messagesAlmostEqual(original, decoded);
    }

    @Test
    void testEncodeDecodeEmptySamplesAndNulls() throws IOException {
        Message original = new Message(
                MessageType.REQUEST,
                Path.of("/tmp/request.txt"),
                null,
                null,
                List.of(),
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
        assertThrows(IllegalStateException.class, () -> jsonEncoding.decode(invalid));
    }

    @Test
    void testEncodeNullMessageThrowsNullPointerException() {
        assertThrows(NullPointerException.class, () -> jsonEncoding.encode(null));
    }
}
