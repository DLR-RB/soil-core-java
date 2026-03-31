package soil.primitives;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A message to transmit between components.
 */
public record Message(
    @NotNull MessageType type,
    @NotNull Path path,
    @NotNull MessageTree tree,
    @Nullable Long count,
    @Nullable Long depth,
    @Nullable Instant end,
    @Nullable Long id
) {

    public @Nullable Value value() {
        return tree.value();
    }

    public @Nullable Instant time() {
        return tree.time();
    }

    public @NotNull List<Sample> samples() {
        return tree.samples();
    }

    public @Nullable Map<String, MessageTree> children() {
        return tree.children();
    }

    /** Returns the single sample corresponding to `value`, if present */
    @Nullable
    public Sample sample() {
        Value value = value();
        Instant time = time();
        if (value == null) {
            return null;
        }
        return new Sample(value, time != null ? time : Instant.now());
    }

    /** Indicates if the message contains any samples */
    public boolean hasSamples() {
        return !tree().isEmpty();
    }

    /** Returns all samples in the message (not necessarily sorted) */
    public List<Sample> allSamples() {
        return tree.allSamples();
    }

    @Override
    public String toString() {
        String result = type + "(path: " + path;
        if (tree != null) {
            result += ", tree: " + tree.contentDescription();
        }
        if (count != null) {
            result += ", count: " + count;
        }
        if (depth != null) {
            result += ", depth: " + depth;
        }
        if (end != null) {
            result += ", end: " + end;
        }
        if (id != null) {
            result += ", id: " + id;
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
            new MessageTree(null, timestamp),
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
            new MessageTree(value, timestamp),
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

    public static Message tree(
        @NotNull SampleTree tree,
        @NotNull Path path
    ) {
        return new Message(MessageType.DATA, path, MessageTree.from(tree), null, null, null, null);
    }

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
            new MessageTree(samples),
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
            new MessageTree(null, start),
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
            new MessageTree(null, start),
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
            MessageTree.empty(),
            null,
            depth,
            null,
            subscription
        );
    }
}
