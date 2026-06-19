package soil.primitives;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

public class TimestampTest {

    @Test
    void testIsAfter() {
        assertFalse(Timestamp.isAfter(null, null));
        assertFalse(Timestamp.isAfter(null, Instant.now()));
        assertFalse(Timestamp.isAfter(Instant.now(), null));
        assertTrue(Timestamp.isAfter(Instant.now().plusMillis(1), null));
        assertFalse(Timestamp.isAfter(null, Instant.now().plusMillis(1)));
        Instant now = Instant.now();
        assertFalse(Timestamp.isAfter(now, now.plusNanos(1)));
        assertTrue(Timestamp.isAfter(now.plusNanos(1), now));
        assertFalse(Timestamp.isAfter(now, now));
    }

    @Test
    void testIsBefore() {
        assertFalse(Timestamp.isBefore(null, null));
        assertFalse(Timestamp.isBefore(null, Instant.now()));
        assertFalse(Timestamp.isBefore(Instant.now(), null));
        assertFalse(Timestamp.isBefore(Instant.now().plusMillis(1), null));
        assertTrue(Timestamp.isBefore(null, Instant.now().plusMillis(1)));
        Instant now = Instant.now();
        assertTrue(Timestamp.isBefore(now, now.plusNanos(1)));
        assertFalse(Timestamp.isBefore(now.plusNanos(1), now));
        assertFalse(Timestamp.isBefore(now, now));
    }

}
