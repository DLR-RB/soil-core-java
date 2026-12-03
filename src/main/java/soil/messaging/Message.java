package soil.messaging;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Timestamp;
import soil.data.Value;


/**
 * A message to transmit between components.
 * @param type The message type (e.g. DATA)
 * @param path The path targeted by the message content
 * @param tree The data of a data message
 * @param time The timestamp of a sample or the start of an interval
 * @param count The maximum number of samples (requests and deletions), or the total number of messages (responses)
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

    /**
     * Create a message. The timestamps are rounded to microseconds.
     */
    public Message {
        time = Timestamp.withPrecision(time);
        end = Timestamp.withPrecision(end);
    }

    /**
     * Get the samples at the path
     * @return The samples at the path defined in the message
     */
    public @NotNull List<Sample> samples() {
        return tree.samples();
    }

    /**
     * Get the children of the node at the message path
     * @return The children of the message node
     */
    public @NotNull Map<String, SampleTree> children() {
        return tree.children;
    }

    /**
     * Get a single sample at the path
     * @return the single sample corresponding to `value`, if present
     */
    public @Nullable Sample sample() {
        List<Sample> samples = tree.samples();
        if (samples.size() != 1) {
            return null;
        }
        return samples.getFirst();
    }

    /**
     * Indicates if the message contains any samples
     * @return true, if the node at the message path has samples
     */
    public boolean hasSamples() {
        return !tree().isEmpty();
    }

    @Override
    public @NotNull String toString() {
        String result = type + "(path: " + path;
        if (!tree.isEmpty()) {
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
     * <br>
     * The message type is set to DATA.
     *
     * @param request   The id of the original request
     * @param path      The path of the original request
     * @param timestamp Optional processing timestamp
     * @return The message with the data set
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
     * Create an acknowledgement message that doesn't contain data
     * @param request The id of the request to acknowledge
     * @param path The path of the message
     * @return The message with the data set
     */
    public static Message acknowledge(long request, @NotNull Path path) {
        return acknowledge(request, path, null);
    }

    // MARK: Data messages


    /**
     * Create a push message transmitting a single value.
     * @param value The value at the path
     * @param path The path associated with the value to transmit
     * @param timestamp The optional timestamp associated with the value
     * @param request The request identifier
     * @param totalMessages The total number of messages in the request
     * @return The message with the data set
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

    /**
     * Create a push message transmitting a single value.
     * @param value The value at the path
     * @param path The path associated with the value to transmit
     * @return The message with the data set
     */
    public static Message value(@NotNull Value value, @NotNull Path path) {
        return value(value, path, null, null, null);
    }

    /**
     * Create a push message transmitting a tree
     * @param tree The tree at the path
     * @param path The path associated with the tree to transmit
     * @return The message with the data set
     */
    public static Message tree(@NotNull SampleTree tree, @NotNull Path path) {
        return tree(tree, path, null, null);
    }

    /**
     * Create a push message transmitting a tree
     * @param tree The tree at the path
     * @param path The path associated with the tree to transmit
     * @param request The request identifier
     * @param totalMessages The total number of messages in the request
     * @return The message with the data set
     */
    public static Message tree(
        @NotNull SampleTree tree,
        @NotNull Path path,
        @Nullable Long request,
        @Nullable Long totalMessages
    ) {
        return new Message(MessageType.DATA, path, tree, null, totalMessages, null, null, request);
    }

    /**
     * Create a message transmitting multiple samples.
     * @param samples The samples at the path
     * @param path The path where the samples are located
     * @param request The request identifier
     * @param totalMessages The total number of messages in the request
     * @return The message with the data set
     */
    public static Message samples(
        @NotNull List<Sample> samples,
        @NotNull Path path,
        @Nullable Long request,
        @Nullable Long totalMessages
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

    /**
     * Create a message transmitting multiple samples.
     * @param samples The samples at the path
     * @param path The path where the samples are located
     * @return The message with the data set
     */
    public static Message samples(@NotNull List<Sample> samples, @NotNull Path path) {
        return samples(samples, path, null, null);
    }

    // MARK: History

    /**
     * Create a data request message.
     * @param path The requested path
     * @param start The start of the requested interval
     * @param end The end of the requested interval
     * @param limit The maximum number of samples per node
     * @param depth The maximum depth of the node
     * @param id The id of the request
     * @return The message with the data set
     */
    public static Message request(
        @NotNull Path path,
        @Nullable Instant start,
        @Nullable Instant end,
        @Nullable Long limit,
        @Nullable Long depth,
        @Nullable Long id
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

    /**
     * Create a data request message.
     * @param path The requested path
     * @return The message with the data set
     */
    public static Message request(@NotNull Path path) {
        return request(path, null, null, null, null, null);
    }

    // MARK: Deletion messages


    /**
     * Create a deletion request message.
     * @param path The path at which to delete
     * @param start The start of the interval to delete (exclusive)
     * @param end The end of the interval to delete (inclusive)
     * @param limit The maximum number of samples to delete for each node, selected in the order of requests
     * @param depth The depth beneath the path to delete
     * @return The message with the data set
     */
    public static Message delete(
        @NotNull Path path,
        @Nullable Instant start,
        @Nullable Instant end,
        @Nullable Long limit,
        @Nullable Long depth
    ) {
        return new Message(
            MessageType.DELETION_REQUEST,
            path,
            SampleTree.empty(),
            start,
            limit,
            depth,
            end,
            null
        );
    }

    /**
     * Create a deletion request for all data at a path, including sub-paths
     * @param path The path to delete
     * @return The message with the data set
     */
    public static Message delete(@NotNull Path path) {
        return delete(path, null, null, null, null);
    }

    // MARK: Subscription messages

    /**
     * Subscription inclusion request.
     * @param path The path to include
     * @param depth The depth to include below the path
     * @return The message with the data set
     */
    public static Message subscribe(
        @NotNull Path path,
        @Nullable Long depth
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_INCLUSION,
            path,
            depth
        );
    }

    /**
     * Subscription exclusion request.
     * @param path The path to exclude
     * @param depth The depth to exclude below the path
     * @return The message with the data set
     */
    public static Message unsubscribe(
        @NotNull Path path,
        @Nullable Long depth
    ) {
        return subscriptionRequest(
            MessageType.SUBSCRIPTION_EXCLUSION,
            path,
            depth
        );
    }

    /**
     * Delete subscription rules.
     * @param path The path for which to delete the rules
     * @param depth The depth to delete below the path
     * @return The message with the data set
     */
    public static Message deleteRules(
        @NotNull Path path,
        @Nullable Long depth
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
    private static Message subscriptionRequest(
        MessageType type,
        @NotNull Path path,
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
