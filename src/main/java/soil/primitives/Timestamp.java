package soil.primitives;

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
     *
     * If any of the values is null, then the current time is used.
     * @param lhs The instant that should be before rhs
     * @param rhs The instant that should be after lhs
     * @return true, if lhs is before rhs, using the current time for null values
     */
    public static boolean isBefore(@Nullable Instant lhs, @Nullable Instant rhs) {
        return compare(lhs, rhs) < 0;
    }

    /**
     * Compute if lhs is after rhs.
     *
     * If any of the values is null, then the current time is used.
     * @param lhs The instant that should be after rhs
     * @param rhs The instant that should be before lhs
     * @return true, if lhs is after rhs, using the current time for null values
     */
    public static boolean isAfter(@Nullable Instant lhs, @Nullable Instant rhs) {
        return compare(lhs, rhs) > 0;
    }

    /**
     * Compare two nullable timestamps.
     *
     * @param lhs the first timestamp (current time assumed if null)
     * @param rhs the other timestamp (current time assumed if null)
     * @return negative if lhs is earlier, positive if later, 0 if equal
     */
    public static int compare(@Nullable Instant lhs, @Nullable Instant rhs) {
        if (lhs != null) {
            if (rhs != null) {
                return lhs.compareTo(rhs);
            }
            return lhs.compareTo(Instant.now());
        }
        // lhs is null
        if (rhs == null) {
            // Both are null, so at the same time
            return 0;
        }
        return Instant.now().compareTo(rhs);
    }

    /**
     * Asserts that two Instants match up to milliseconds.
     *
     * @param one the actual Instant
     * @param two the expected Instant
     * @param tolerance maximum allowed difference
     */
    public static boolean areEssentiallyEqual(@NotNull Instant one, @NotNull Instant two) {
        if (one == null || two == null) { return false; }

        Duration diff = Duration.between(one, two).abs();
        return diff.compareTo(Duration.ofMillis(1)) <= 0;
    }
}
