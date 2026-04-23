package soil.primitives;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MessageTest {

    @Test
    void testMessageHasSamples() {
        Message msg = new Message(
                MessageType.DATA,
                new Path("sensor", "temperature"),
                SampleTree.empty(),
                null,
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
                new SampleTree(
                    val,
                    Instant.now()),
                null,
                null,
                null,
                null,
                null
        );

        assertTrue(msgWithValue.hasSamples());
        assertNotNull(msgWithValue.sample());
    }
}
