package de.dlr.soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.messaging.Message;

/**
 * A request for data that is not yet completed.
 */
public final class DataRequest {

    private final Path path;
    private final Instant start;
    private final Instant end;
    private final Long depth;

    /** The tree containing the received samples while waiting for more responses */
    private final SampleTree tree = new SampleTree();

    /** The future to complete when the request finishes */
    private final CompletableFuture<SampleTree> continuation;

    /** Timeout task to cancel if the request completes early */
    private final CompletableFuture<Void> timeout;

    /** The expected number of response messages */
    private Long expectedMessages;

    /** The number of already received messages */
    private final AtomicInteger receivedMessages = new AtomicInteger(0);

    /**
     * Create a new data request
     * @param path The path in the first message
     * @param start The start of the requested interval
     * @param end The end of the requested interval
     * @param depth The depth below the path
     * @param limit The maximum number of samples per node
     * @param continuation A future to update with the completed data
     * @param timeout A future to cancel when the message is complete
     */
    public DataRequest(Path path,
                       Instant start,
                       Instant end,
                       Long depth,
                       Long limit,
                       CompletableFuture<SampleTree> continuation,
                       CompletableFuture<Void> timeout) {
        this.path = path;
        this.start = Timestamp.withPrecision(start);
        this.end = Timestamp.withPrecision(end);
        this.depth = depth;
        this.continuation = continuation;
        this.timeout = timeout;
    }

    /**
     * Complete the request.
     * Cancels the timeout and completes the continuation with the collected tree.
     */
    public synchronized void finish() {
        timeout.cancel(true);
        // Samples received later replace earlier ones with the same timestamp
        tree.removeDuplicateSamples();
        continuation.complete(tree);
    }

    /**
     * Check if a path matches this request.
     * For value requests with depth, sub-paths are allowed.
     */
    private boolean matches(Path other) {
        if (!other.hasPrefix(path)) {
            return false;
        }
        if (depth == null) {
            return true;
        }
        int remainingDepth = other.size() - path.size();
        return remainingDepth <= depth;
    }

    /**
     * Update the active request with a response message.
     *
     * @param response The message to process
     * @return true if the message matched and was processed
     */
    public synchronized boolean update(Message response) {
        // All responses with the request id count towards the total number of messages,
        // even if their content doesn't match the request
        updateExpectedMessageCount(response.count());
        receivedMessages.incrementAndGet();

        if (!matches(response.path())) {
            return false;
        }

        insert(response.tree(), response.path());
        return true;
    }

    /**
     * Restrict samples to the requested interval.
     */
    private @NotNull List<Sample> limit(List<Sample> samples) {
        // Samples without timestamp are treated as "end of time"
        if (start == null) {
            if (end == null) return samples;
            return samples.stream().filter(s -> !s.isAfter(end)).toList();
        }

        if (end == null) {
            return samples.stream().filter(s -> s.isAfter(start)).toList();
        }

        if (start.compareTo(end) >= 0) {
            return samples.stream().filter(s -> s.isBefore(start) && !s.isBefore(end)).toList();
        }

        return samples.stream().filter(s -> s.isAfter(start) && !s.isAfter(end)).toList();
    }

    private void insert(SampleTree tree, Path path) {
        // Only accept the data that matches the request
        if (!matches(path)) {
            return;
        }
        if (!tree.samples().isEmpty()) {
            insert(tree.samples(), path);
        } else if (tree.children.isEmpty()) {
            // Nodes without samples are kept (e.g. the response to a count of 0)
            this.tree.getOrCreateTree(path.removingPrefix(this.path));
        }
        for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
            insert(entry.getValue(), path.appending(entry.getKey()));
        }
    }

    /**
     * Insert samples into the tree at the relative path of the request.
     */
    private void insert(List<Sample> samples, Path fullPath) {
        List<Sample> relevant = limit(samples);
        if (relevant.isEmpty()) return;

        Path relative = fullPath.removingPrefix(path);
        tree.insert(relevant, relative);
    }

    /**
     * Update the expected number of messages for this request.
     */
    private void updateExpectedMessageCount(Long count) {
        if (count == null) {
            return;
        }

        if (expectedMessages == null) {
            expectedMessages = count;
            return;
        }

        if (!count.equals(expectedMessages) && count > expectedMessages) {
            expectedMessages = count;
        }
    }

    /**
     * Indicates if the request has received all expected messages
     * @return true, if all messages were received
     * */
    public synchronized boolean hasReceivedAllExpectedMessages() {
        return expectedMessages != null && receivedMessages.get() >= expectedMessages;
    }
}
