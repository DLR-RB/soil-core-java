package de.dlr.soil.data;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A type to provide timestamp helper functions.
 * <br>
 * Timestamps of samples and messages have a precision of one microsecond.
 * Such timestamps survive a round trip through the standard encodings, which represent them
 * as floating-point seconds (see "Timestamp precision" in the SOIL data model specification).
 * This holds for dates before the year 2106.
 */
public final class Timestamp {

    private Timestamp() {} // prevent instantiation

    /**
     * Create an Instant from a Unix timestamp (seconds since epoch).
     * Fractional seconds are rounded to the nearest microsecond.
     *
     * @param unixSeconds seconds since 1970-01-01T00:00:00Z
     * @return the corresponding Instant
     */
    public static @NotNull Instant fromUnix(double unixSeconds) {
        double secs = Math.floor(unixSeconds);
        long micros = Math.round((unixSeconds - secs) * 1_000_000);
        return Instant.ofEpochSecond((long) secs, micros * 1_000);
    }

    /**
     * Create an Instant from a Unix timestamp, limited to the supported range.
     * <br>
     * Values outside of the range of Instant (including infinity) result in its earliest or latest timestamp
     * with a precision of one microsecond. This is used to decode timestamps received from other components.
     *
     * @param unixSeconds seconds since 1970-01-01T00:00:00Z
     * @return the corresponding Instant
     * @throws IllegalArgumentException if the value is NaN
     */
    public static @NotNull Instant fromUnixClamped(double unixSeconds) {
        if (Double.isNaN(unixSeconds)) {
            throw new IllegalArgumentException("Timestamp is NaN");
        }
        try {
            return fromUnix(unixSeconds);
        } catch (DateTimeException e) {
            return unixSeconds < 0 ? Instant.MIN : withPrecision(Instant.MAX);
        }
    }

    /**
     * Round a timestamp to the precision of one microsecond.
     * <br>
     * Timestamps at the upper limit of Instant are rounded down.
     *
     * @param time The timestamp to round
     * @return The timestamp with microsecond precision, or null, if no timestamp is provided
     */
    @Contract("null -> null; !null -> !null")
    public static @Nullable Instant withPrecision(@Nullable Instant time) {
        if (time == null) {
            return null;
        }
        int remainder = time.getNano() % 1_000;
        if (remainder == 0) {
            return time;
        }
        if (remainder < 500 || time.isAfter(Instant.MAX.minusNanos(1_000))) {
            return time.minusNanos(remainder);
        }
        return time.plusNanos(1_000 - remainder);
    }

    /**
     * Compute if lhs is before rhs.
     * <br>
     * A null value is treated as "end of time", i.e. after all other timestamps.
     * @param lhs The instant that should be before rhs
     * @param rhs The instant that should be after lhs
     * @return true, if lhs is before rhs
     */
    public static boolean isBefore(@Nullable Instant lhs, @Nullable Instant rhs) {
        return compare(lhs, rhs) < 0;
    }

    /**
     * Compute if lhs is after rhs.
     * <br>
     * A null value is treated as "end of time", i.e. after all other timestamps.
     * @param lhs The instant that should be after rhs
     * @param rhs The instant that should be before lhs
     * @return true, if lhs is after rhs
     */
    public static boolean isAfter(@Nullable Instant lhs, @Nullable Instant rhs) {
        return compare(lhs, rhs) > 0;
    }

    /**
     * Compare two nullable timestamps.
     * <br>
     * Missing timestamps are treated as "end of time", so that they are sorted after
     * all samples with a timestamp (see the SOIL data model specification).
     *
     * @param lhs the first timestamp ("end of time" if null)
     * @param rhs the other timestamp ("end of time" if null)
     * @return negative if lhs is earlier, positive if later, 0 if equal
     */
    public static int compare(@Nullable Instant lhs, @Nullable Instant rhs) {
        if (lhs == null) {
            return rhs == null ? 0 : 1;
        }
        if (rhs == null) {
            return -1;
        }
        return lhs.compareTo(rhs);
    }

    /**
     * Asserts that two Instants match up to milliseconds.
     *
     * @param one the actual Instant
     * @param two the expected Instant
     * @return true, if the two timestamps are equal with millisecond precision.
     */
    public static boolean areEssentiallyEqual(@NotNull Instant one, @NotNull Instant two) {
        Duration diff = Duration.between(one, two).abs();
        return diff.compareTo(Duration.ofMillis(1)) <= 0;
    }
}
