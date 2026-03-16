package soil.primitives;

import java.time.Instant;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

/**
 * Represents a timestamped value in the system.
 * <p>
 * This class is immutable and comparable by timestamp. It is analogous to the
 * Swift `Sample` struct and can store any {@link Value} along with its
 * associated timestamp.
 * </p>
 */
public record Sample(Value value, Instant timestamp) implements Comparable<Sample> {

    /**
     * Create a sample with the given value and the current timestamp.
     *
     * @param value the value to store
     */
    public Sample(@NotNull Value value) {
        this(value, Instant.now());
    }

    /**
     * Compare two samples by timestamp.
     *
     * @param other the other sample
     * @return negative if this is earlier, positive if later, 0 if equal
     */
    @Override
    public int compareTo(Sample other) {
        return this.timestamp.compareTo(other.timestamp);
    }

    /**
     * Ensure non-null value and timestamp.
     */
    public Sample {
        Objects.requireNonNull(value, "value cannot be null");
        Objects.requireNonNull(timestamp, "timestamp cannot be null");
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
        return value + " (" + timestamp + ')';
    }

    /**
     * Checks if this instant is after the specified instant.
     * The comparison is based on the time-line position of the instants.

     * @param other the other instant to compare to, not null
     * @return true if this sample timestamp is after the specified sample's timestamp
     * @throws NullPointerException - if other is null
     */
    public boolean isAfter(Sample other) {
        return timestamp.isAfter(other.timestamp);
    }
}
