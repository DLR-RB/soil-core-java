package de.dlr.soil.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;


public class TimestampTest {

    @Test
    void testIsAfter() {
        assertFalse(Timestamp.isAfter(null, null));
        // Missing timestamps are treated as "end of time" (Model.md, "Sample")
        assertFalse(Timestamp.isAfter(Instant.now().plusSeconds(3600), null));
        assertTrue(Timestamp.isAfter(null, Instant.now().plusSeconds(3600)));
        assertTrue(Timestamp.isAfter(null, Instant.MAX));
        Instant now = Instant.now();
        assertFalse(Timestamp.isAfter(now, now.plusNanos(1)));
        assertTrue(Timestamp.isAfter(now.plusNanos(1), now));
        assertFalse(Timestamp.isAfter(now, now));
    }

    @Test
    void testIsBefore() {
        assertFalse(Timestamp.isBefore(null, null));
        // Missing timestamps are treated as "end of time" (Model.md, "Sample")
        assertTrue(Timestamp.isBefore(Instant.now().plusSeconds(3600), null));
        assertFalse(Timestamp.isBefore(null, Instant.now().plusSeconds(3600)));
        assertTrue(Timestamp.isBefore(Instant.MAX, null));
        Instant now = Instant.now();
        assertTrue(Timestamp.isBefore(now, now.plusNanos(1)));
        assertFalse(Timestamp.isBefore(now.plusNanos(1), now));
        assertFalse(Timestamp.isBefore(now, now));
    }

}
