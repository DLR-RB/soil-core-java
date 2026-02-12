package soil.primitives;

import java.time.Instant;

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
    public static Instant fromUnix(double unixSeconds) {
        long secs = (long) unixSeconds;
        long nanos = (long) ((unixSeconds - secs) * 1_000_000_000L);
        return Instant.ofEpochSecond(secs, nanos);
    }
}
