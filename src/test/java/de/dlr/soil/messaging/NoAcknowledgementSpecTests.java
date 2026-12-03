package de.dlr.soil.messaging;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Messages.md ("No acknowledgements"): SOIL defines no acknowledgements.
 * Only requests have responses, all other messages are not answered.
 */
class NoAcknowledgementSpecTests {

    @Test
    void messageHasNoAcknowledgementFactory() {
        // A generic acknowledgement doesn't exist, so the library must not offer a way to create one
        var names = Arrays.stream(Message.class.getMethods()).map(Method::getName).filter(n -> n.toLowerCase().contains("ack")).toList();
        assertEquals(java.util.List.of(), names);
    }
}
