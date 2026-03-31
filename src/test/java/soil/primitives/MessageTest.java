package soil.primitives;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MessageTest {

    @Test
    void testMessageHasSamples() {
        Message msg = new Message(
                MessageType.DATA,
                new Path("sensor", "temperature"),
                MessageTree.empty(),
                null,
                null,
                null,
                null
        );

        assertFalse(msg.hasSamples());

        Value val = new Value.IntegerValue(42);
        Message msgWithValue = new Message(
                MessageType.DATA,
                new Path("sensor", "temperature"),
                new MessageTree(
                    val,
                    Instant.now()),
                null,
                null,
                null,
                null
        );

        assertTrue(msgWithValue.hasSamples());
        assertNotNull(msgWithValue.sample());
    }

    @Test
    void testAllSamplesCombinesValueAndList() {
        Value val = new Value.IntegerValue(1);
        Sample extra = new Sample(new Value.IntegerValue(2));
        Message msg = new Message(
                MessageType.DATA,
                new Path("sensor"),
                new MessageTree(
                    val,
                    Instant.now(),
                    List.of(extra),
                    Map.of()),
                null,
                null,
                null,
                null
        );

        assertEquals(2, msg.allSamples().size());
    }
}
