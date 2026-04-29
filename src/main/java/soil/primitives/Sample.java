package soil.primitives;

import java.time.Instant;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a timestamped value in the system.
 * <p>
 * This class is immutable and comparable by timestamp. It is analogous to the
 * Swift `Sample` struct and can store any {@link Value} along with its
 * associated timestamp.
 * </p>
 */
public record Sample(@NotNull Value value, @Nullable Instant timestamp) implements Comparable<Sample> {

    /**
     * Create a sample with the given value.
     *
     * @param value the value to store
     */
    public Sample(@NotNull Value value) {
        this(value, null);
    }

    /**
     * Compare two samples by timestamp.
     *
     * @param other the other sample
     * @return negative if this is earlier, positive if later, 0 if equal
     */
    @Override
    public int compareTo(Sample other) {
        return Timestamp.compare(this.timestamp, other.timestamp);
    }

    /**
     * Ensure non-null value and timestamp.
     */
    public Sample {
        Objects.requireNonNull(value, "value cannot be null");
    }

    /**
     * The time of the sample, either the included timestamp or the current time.
     * @return The timestamp or the current time.
     */
    public @NotNull Instant time() {
        if (timestamp != null) {
            return timestamp;
        }
        return Instant.now();
    }

    /**
     * Returns a string representation of the Sample.
     * <p>
     * Includes the value and the timestamp in ISO-8601 format.
     * </p>
     *
     * @return a human-readable string
     */
    @Override
    public String toString() {
        if (timestamp == null) {
            return value + " (now)";
        }
        return value + " (" + timestamp + ')';
    }

    /**
     * Checks if this sample is after the specified sample.
     * The comparison is based on the time-line position of the instants.

     * @param other the other sample to compare to
     * @return true if this sample timestamp is after the specified sample's timestamp
     */
    public boolean isAfter(Sample other) {
        return Timestamp.isAfter(timestamp, other.timestamp);
    }

    /**
     * Checks if this sample is before the specified instant.
     * The comparison is based on the time-line position of the instants.

     * @param other the other sample to compare to
     * @return true if this sample timestamp is before the specified sample's timestamp
     * @throws NullPointerException - if other is null
     */
    public boolean isBefore(Sample other) {
        return Timestamp.isBefore(timestamp, other.timestamp);
    }
}
