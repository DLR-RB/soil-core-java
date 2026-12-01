package soil.data;

import java.time.Duration;
import java.time.Instant;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A type to provide timestamp helper functions.
 */
public final class Timestamp {

    private Timestamp() {} // prevent instantiation

    /**
     * Create an Instant from a Unix timestamp (seconds since epoch).
     * Supports fractional seconds.
     *
     * @param unixSeconds seconds since 1970-01-01T00:00:00Z
     * @return the corresponding Instant
     */
    public static @NotNull Instant fromUnix(double unixSeconds) {
        long secs = (long) unixSeconds;
        long nanos = (long) ((unixSeconds - secs) * 1_000_000_000L);
        return Instant.ofEpochSecond(secs, nanos);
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
