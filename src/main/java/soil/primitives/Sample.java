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
     * Create a sample with a value and an optional timestamp.
     */
    public Sample {
        Objects.requireNonNull(value, "value cannot be null");
    }

    /**
     * Create a sample with the given value and without a timestamp.
     *
     * @param value The value contained in the sample
     */
    public Sample(@NotNull Value value) {
        this(value, null);
    }

    /**
     * Create a sample from a value with the current time
     * @param value The value contained in the sample
     * @return The sample, set to the current time.
     */
    static @NotNull Sample fromCurrentValue(@NotNull Value value) {
        return new Sample(value, Instant.now());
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
     * Create a new sample with the same value and the current time.
     * @return The sample with the current time.
     */
    public @NotNull Sample withCurrentTime() {
        return fromCurrentValue(value);
    }

    /**
     * Create a sample with the same value and a time set.
     *
     * A new sample with the current time is created, if the timestamp is not set.
     * @return The sample with the time set.
     */
    public @NotNull Sample withTimeSet() {
        if (timestamp == null) {
            return fromCurrentValue(value);
        } else {
            return this;
        }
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
     * The current time will be used if any sample has no timestamp set.

     * @param other the other sample to compare to
     * @return true if this sample timestamp is after the specified sample's timestamp
     */
    public boolean isAfter(Sample other) {
        return Timestamp.isAfter(timestamp, other.timestamp);
    }

    /**
     * Checks if this sample is after the specified instant.
     * The comparison is based on the time-line position of the instants.
     * If no value is provided, then the current time is used.

     * @param other the timestamp to compare to
     * @return true if this sample timestamp is after the specified timestamp
     */
    public boolean isAfter(Instant other) {
        return Timestamp.isAfter(timestamp, other);
    }

    /**
     * Checks if this sample is before the specified sample.
     * The comparison is based on the time-line position of the sample timestamps.
     * The current time will be used if any sample has no timestamp set.

     * @param other the other sample to compare to
     * @return true if this sample timestamp is before the specified sample's timestamp
     */
    public boolean isBefore(Sample other) {
        return Timestamp.isBefore(timestamp, other.timestamp);
    }

    /**
     * Checks if this sample is before the specified instant.
     * The comparison is based on the time-line position of the instants.
     * If no value is provided, then the current time is used.

     * @param other the other sample to compare to
     * @return true if this sample timestamp is before the specified timestamp
     */
    public boolean isBefore(@Nullable Instant other) {
        return Timestamp.isBefore(timestamp, other);
    }

    /**
     * Compare this sample to another sample.
     *
     * Samples are equal if their values are equal,
     * and if their timestamps match up to the millisecond.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if ((obj instanceof Sample other)) {
            if (!value.equals(other.value)) {
                return false;
            }
            if (timestamp == null) {
                return other.timestamp == null;
            }
            if (other.timestamp == null) {
                return false;
            }
            return Timestamp.areEssentiallyEqual(timestamp, other.timestamp);
        }
        return false;
    }
}
