package de.dlr.soil.messaging;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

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
