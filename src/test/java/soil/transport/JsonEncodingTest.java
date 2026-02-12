package soil.transport;

import org.junit.jupiter.api.Test;

import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.utils.InstantAssertions;
import soil.primitives.Path;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JsonEncodingTest {

    private final JsonEncoding encoding = new JsonEncoding();

    @Test
    void testEncodeDecodeMessageWithValue() throws Exception {
        Value value = new Value.IntegerValue(42);
        Path path = new Path(List.of("sensor", "temperature"));
        Message original = new Message(
                MessageType.DELETION_REQUEST,
                path,
                value,
                null,
                List.of(),
                null,
                null,
                null,
                1l
        );

        byte[] json = encoding.encode(original);
        String jsonString = new String(json, StandardCharsets.UTF_8);
        assertEquals("{\"type\":2,\"path\":[\"sensor\",\"temperature\"],\"valueType\":2,\"value\":42,\"id\":1}", jsonString);
        System.err.println(jsonString);


        Message decoded = encoding.decode(json);

        // Assert
        assertEquals(original.type(), decoded.type(), "MessageType should match");
        assertEquals(original.path(), decoded.path(), "Path should match");
        assertNotNull(decoded.value(), "Value should not be null");
        assertTrue(decoded.value() instanceof Value.IntegerValue);
        assertEquals(((Value.IntegerValue) value).value(), ((Value.IntegerValue) decoded.value()).value());
    }

    @Test
    void testEncodeDecodeMessageWithSamples() throws Exception {
        Sample sample1 = new Sample(new Value.DoubleValue(3.14), java.time.Instant.now());
        Sample sample2 = new Sample(new Value.DoubleValue(2.71), java.time.Instant.now());
        List<Sample> samples = List.of(sample1, sample2);
        Path path = new Path("sensor", "humidity");
        Message original = new Message(
                MessageType.DATA,
                path,
                null,
                null,
                samples,
                null,
                null,
                null,
                2l
        );

        byte[] json = encoding.encode(original);
        Message decoded = encoding.decode(json);

        assertEquals(original.samples().size(), decoded.samples().size(), "Samples count should match");
        for (int i = 0; i < samples.size(); i++) {
            assertEquals(samples.get(i).value(), decoded.samples().get(i).value());
            InstantAssertions.assertInstantClose(decoded.samples().get(i).timestamp(), samples.get(i).timestamp(), Duration.ofMillis(1));
        }
    }

    @Test
    void testEncodeDecodeMessageWithAllFields() throws Exception {
        Value value = new Value.StringValue("hello");
        Path path = new Path("device", "status");
        Instant time = Instant.now();
        Instant end = time.plusSeconds(60);
        Message original = new Message(
                MessageType.REQUEST,
                path,
                value,
                time,
                List.of(),
                10l,
                2l,
                end,
                42l
        );

        byte[] json = encoding.encode(original);
        Message decoded = encoding.decode(json);

        assertEquals(original.type(), decoded.type());
        assertEquals(original.path(), decoded.path());
        assertEquals(original.value().getClass(), decoded.value().getClass());
        assertEquals(original.value(), decoded.value());
        InstantAssertions.assertInstantClose(decoded.time(), original.time(), Duration.ofMillis(1));
        InstantAssertions.assertInstantClose(decoded.end(), original.end(), Duration.ofMillis(1));
        assertEquals(original.count(), decoded.count());
        assertEquals(original.depth(), decoded.depth());
        assertEquals(original.id(), decoded.id());
    }
}
