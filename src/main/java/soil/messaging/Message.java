package soil.messaging;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Value;


/**
 * A message to transmit between components.
 * @param type The message type (e.g. DATA)
 * @param path The path targeted by the message content
 * @param tree The data of a data message
 * @param time The timestamp of a sample or the start of an interval
 * @param count The maximum number of samples, or the total number of messages
 * @param depth The depth of a request
 * @param end The end of an interval
 * @param id The id of a request
 */
public record Message(
    @NotNull MessageType type,
    @NotNull Path path,
    @NotNull SampleTree tree,
    @Nullable Instant time,
    @Nullable Long count,
    @Nullable Long depth,
    @Nullable Instant end,
    @Nullable Long id
) {

    public @NotNull List<Sample> samples() {
        return tree.samples();
    }

    public @Nullable Map<String, SampleTree> children() {
        return tree.children();
    }

    /** Returns the single sample corresponding to `value`, if present */
    public @Nullable Sample sample() {
        List<Sample> samples = tree.samples();
        if (samples.size() != 1) {
            return null;
        }
        return samples.get(0);
    }

    /** Indicates if the message contains any samples */
    public boolean hasSamples() {
        return !tree().isEmpty();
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

    // MARK: Acknowledgement messages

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
        @NotNull Path path,
        @Nullable Instant timestamp
    ) {
        return new Message(
            MessageType.DATA,
            path,
            SampleTree.empty(),
            timestamp,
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

    // MARK: Data messages

    /**
     * Create a push message transmitting a single value.
     */
    public static Message value(
        @NotNull Value value,
        @NotNull Path path,
        @Nullable Instant timestamp,
        @Nullable Long request,
        @Nullable Long totalMessages
    ) {
        return new Message(
            MessageType.DATA,
            path,
            new SampleTree(value, timestamp),
            null,
            totalMessages,
            null,
            null,
            request
        );
    }

    public static Message value(Value value, Path path) {
        return value(value, path, null, null, null);
    }

    public static Message tree(@NotNull SampleTree tree, @NotNull Path path) {
        return tree(tree, path, null, null);
    }

    public static Message tree(
        @NotNull SampleTree tree,
        @NotNull Path path,
        Long request,
        Long totalMessages
    ) {
        return new Message(MessageType.DATA, path, tree, null, totalMessages, null, null, request);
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
            new SampleTree(samples),
            null,
            totalMessages,
            null,
            null,
            request
        );
    }

    public static Message samples(List<Sample> samples, Path path) {
        return samples(samples, path, null, null);
    }

    // MARK: History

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
            SampleTree.empty(),
            start,
            limit,
            depth,
            end,
            id
        );
    }

    public static Message request(Path path) {
        return request(path, null, null, null, null, null);
    }

    // MARK: Deletion messages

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
            SampleTree.empty(),
            start,
            null,
            depth,
            end,
            id
        );
    }

    public static Message delete(Path path) {
        return delete(path, null, null, null, null);
    }

    // MARK: Subscription messages

    /**
     * Subscription inclusion request.
     */
    public static Message subscribe(
        Path path,
        Long depth
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_INCLUSION,
            path,
            depth
        );
    }

    /**
     * Subscription exclusion request.
     */
    public static Message unsubscribe(
        Path path,
        Long depth
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_EXCLUSION,
            path,
            depth
        );
    }

    /**
     * Delete subscription rules.
     */
    public static Message deleteRules(
        Path path,
        Long depth
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_DELETION,
            path,
            depth
        );
    }

    /**
     * Base subscription request builder.
     */
    public static Message subscriptionRequest(
        MessageType type,
        Path path,
        @Nullable Long depth
    ) {
        return new Message(
            type,
            path,
            SampleTree.empty(),
            null,
            null,
            depth,
            null,
            null
        );
    }
}
