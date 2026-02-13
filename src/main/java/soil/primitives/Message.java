package soil.primitives;

import java.time.Instant;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A message to transmit between components.
 */
public record Message(
    MessageType type,
    Path path,
    @Nullable Value value,
    @Nullable Instant time,
    List<Sample> samples,
    @Nullable Long count,
    @Nullable Long depth,
    @Nullable Instant end,
    @Nullable Long id
) {

    public Message {
        path = path.copy();
        // Defensive copy for immutability
        samples = List.copyOf(samples);
    }

    /** Returns the single sample corresponding to `value`, if present */
    @Nullable
    public Sample sample() {
        if (value == null) {
            return null;
        }
        return new Sample(value, time != null ? time : Instant.now());
    }

    /** Indicates if the message contains any samples */
    public boolean hasSamples() {
        return value != null || !samples.isEmpty();
    }

    /** Returns all samples in the message (not necessarily sorted) */
    public List<Sample> allSamples() {
        if (value == null) {
            return samples;
        }
        var all = new java.util.ArrayList<Sample>();
        all.add(new Sample(value, time != null ? time : Instant.now()));
        all.addAll(samples);
        return all;
    }

    @Override
    public String toString() {
        String result = type + "(path: " + path;
        if (value != null) {
            result += " value: " + value;
        }
        if (time != null) {
            result += " time: " + time;
        }
        if (!samples.isEmpty()) {
            result += " samples: " + samples.size();
        }
        if (count != null) {
            result += " count: " + count;
        }
        if (depth != null) {
            result += " depth: " + depth;
        }
        if (end != null) {
            result += " end: " + end;
        }
        if (id != null) {
            result += " id: " + id;
        }
        return result + ")";
    }

    // ------------------------------------------------------------
    // Acknowledge
    // ------------------------------------------------------------

    /**
     * Create an empty acknowledgement message.
     *
     * The message type is set to DATA.
     *
     * @param request   The id of the original request
     * @param path      The path of the original request
     * @param timestamp Optional processing timestamp
     */
    public static Message acknowledge(
        long request,
        Path path,
        Instant timestamp
    ) {
        return new Message(
            MessageType.DATA,
            path,
            null,
            timestamp,
            List.of(),
            null,
            null,
            null,
            request
        );
    }

    /**
     * Overload without timestamp (uses null).
     */
    public static Message acknowledge(long request, Path path) {
        return acknowledge(request, path, null);
    }

    // ------------------------------------------------------------
    // Data — Single Value
    // ------------------------------------------------------------

    /**
     * Create a push message transmitting a single value.
     */
    public static Message value(Value value, Path path, @Nullable Instant timestamp, @Nullable Long request, @Nullable Long totalMessages) {
        return new Message(
            MessageType.DATA,
            path,
            value,
            timestamp,
            List.of(),
            totalMessages,
            null,
            null,
            request
        );
    }

    /**
     * Convenience overloads.
     */
    public static Message value(Value value, Path path) {
        return value(value, path, null, null, null);
    }

    // ------------------------------------------------------------
    // Data — Multiple Samples
    // ------------------------------------------------------------

    /**
     * Create a message transmitting multiple samples.
     */
    public static Message samples(
        List<Sample> samples,
        Path path,
        Long request,
        Long totalMessages
    ) {
        return new Message(
            MessageType.DATA,
            path,
            null,
            null,
            samples,
            totalMessages,
            null,
            null,
            request
        );
    }

    public static Message samples(List<Sample> samples, Path path) {
        return samples(samples, path, null, null);
    }

    // ------------------------------------------------------------
    // Requests — History
    // ------------------------------------------------------------

    /**
     * Create a history request message.
     */
    public static Message request(
        Path path,
        Instant start,
        Instant end,
        Long limit,
        Long depth,
        Long id
    ) {
        return new Message(
            MessageType.REQUEST,
            path,
            null,
            start,
            List.of(),
            limit,
            depth,
            end,
            id
        );
    }

    public static Message request(Path path) {
        return request(path, null, null, null, null, null);
    }

    // ------------------------------------------------------------
    // Requests — Deletion
    // ------------------------------------------------------------

    /**
     * Create a deletion request message.
     */
    public static Message delete(
        Path path,
        Instant start,
        Instant end,
        Long depth,
        Long id
    ) {
        return new Message(
            MessageType.DELETION_REQUEST,
            path,
            null,
            start,
            List.of(),
            null,
            depth,
            end,
            id
        );
    }

    public static Message delete(Path path) {
        return delete(path, null, null, null, null);
    }

    // ------------------------------------------------------------
    // Subscription Operations
    // ------------------------------------------------------------

    /**
     * Subscription inclusion request.
     */
    public static Message include(
        Path path,
        Long depth,
        long subscription
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_INCLUSION,
            subscription,
            path,
            depth
        );
    }

    /**
     * Subscription exclusion request.
     */
    public static Message exclude(
        Path path,
        Long depth,
        long subscription
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_EXCLUSION,
            subscription,
            path,
            depth
        );
    }

    /**
     * Delete subscription rules.
     */
    public static Message deleteRules(
        Path path,
        Long depth,
        long subscription
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_DELETION,
            subscription,
            path,
            depth
        );
    }

    /**
     * Base subscription request builder.
     */
    public static Message subscriptionRequest(
        MessageType type,
        long subscription,
        Path path,
        @Nullable Long depth
    ) {
        return new Message(
            type,
            path,
            null,
            null,
            List.of(),
            null,
            depth,
            null,
            subscription
        );
    }
}
