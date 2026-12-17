package de.dlr.soil.data;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;


class SampleTest {

    @Test
    void testSampleCreation() {
        Value intValue = new Value.IntegerValue(42);
        Sample sample = new Sample(intValue, Instant.now());

        assertEquals(intValue, sample.value());
        assertNotNull(sample.timestamp());
    }

    @Test
    void testSampleComparable() {
        Sample older = new Sample(new Value.IntegerValue(1), Instant.parse("2026-01-01T00:00:00Z"));
        Sample newer = new Sample(new Value.IntegerValue(2), Instant.parse("2026-01-02T00:00:00Z"));

        assertTrue(older.compareTo(newer) < 0);
        assertTrue(newer.compareTo(older) > 0);
    }

    @Test
    void testEqualityUsesExactTimestamps() {
        Instant time = Instant.parse("2026-01-01T00:00:00Z");
        Sample sample = new Sample(Value.of(1), time);
        Sample same = new Sample(Value.of(1), time.plusNanos(100)); // same microsecond
        Sample later = new Sample(Value.of(1), time.plusNanos(1_000));

        assertEquals(sample, same);
        assertEquals(sample.hashCode(), same.hashCode());
        assertNotEquals(sample, later);
    }
}
