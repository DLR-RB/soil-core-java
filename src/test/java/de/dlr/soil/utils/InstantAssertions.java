package de.dlr.soil.utils;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class InstantAssertions {

    private InstantAssertions() {
        // prevent instantiation
    }

    /**
     * Asserts that two Instants are within the given tolerance.
     *
     * @param actual the actual Instant
     * @param expected the expected Instant
     * @param tolerance maximum allowed difference
     */
    public static void assertInstantClose(Instant actual, Instant expected, Duration tolerance) {
        if (actual == null && expected == null) return;

        assertNotNull(actual, () -> "Actual Instant is null, expected: " + expected);
        assertNotNull(expected, () -> "Expected Instant is null, actual: " + actual);

        Duration diff = Duration.between(expected, actual).abs();

        assertTrue(diff.compareTo(tolerance) <= 0,
                () -> "Instants differ by " + diff.toMillis() + "ms, which is more than allowed tolerance of "
                        + tolerance.toMillis() + "ms (actual=" + actual + ", expected=" + expected + ")");
    }
}
