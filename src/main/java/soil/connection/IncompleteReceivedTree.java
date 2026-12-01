package soil.connection;

import java.util.concurrent.Future;

import soil.data.Path;
import soil.data.SampleTree;
import soil.data.SubTree;
import soil.messaging.Message;


/**
 * A request for data that is not completed
 */
public final class IncompleteReceivedTree {

    /**
     * The tree containing the received samples while waiting for more responses
     * <br>
     * Note: The tree is constructed for the root path
     */
    private final SampleTree tree = new SampleTree();

    /**
     * The receiver to forward the tree to on completion
     */
    @FunctionalInterface
    public interface OnComplete {

        /**
         * Accept a tree for a path
         * @param tree The tree to receive
         * @param path The path of the tree
         */
        void accept(SampleTree tree, Path path);
    }

    private final OnComplete onComplete;

    /**
     * The timeout task to cancel if the batch is completed before timing out
     */
    private final Future<?> timeout;

    /**
     * The expected number of response messages, extracted from received responses
     */
    private Long expectedMessages;

    /**
     * The number of already received messages for this batch
     */
    private long receivedMessages = 0;

    /**
     * Create a request for tracking.
     * @param timeout The future to cancel when all data is received
     * @param onComplete The future to call with the completed data
     */
    public IncompleteReceivedTree(Future<?> timeout, OnComplete onComplete) {
        this.timeout = timeout;
        this.onComplete = onComplete;
    }

    /**
     * Complete the request.
     * <br>
     * This function is called regardless if the request is completed or a timeout is reached.
     * The timeout task will be canceled (may already be completed), and the callback is invoked
     * with the available data.
     */
    public void finish() {
        timeout.cancel(true);
        // Samples received later replace earlier ones with the same timestamp
        tree.removeDuplicateSamples();

        // Get the tree for the correct path, not just the root
        SubTree<SampleTree> result = tree.containedTree();
        onComplete.accept(result.tree(), result.path());
    }

    /**
     * Update the active request, run the callback, and check if the request is completed.
     * <br>
     * Note: This function expects that:
     * - the message is a data message
     * - the component id matches the sender of the message
     * - the request id matches this request
     * @param response The received message to update the internal state
     */
    public void update(Message response) {
        updateExpectedMessageCount(response.count());
        receivedMessages++;

        tree.merge(response.tree(), response.path());
    }

    /**
     * Update the number of expected messages if the response contains this info.
     * <br>
     * If a mismatching count is received, the larger one is used.
     */
    private void updateExpectedMessageCount(Long count) {
        if (count == null) {
            return;
        }

        if (expectedMessages == null) {
            expectedMessages = count;
            return;
        }

        if (count.equals(expectedMessages)) {
            return;
        }

        // Application-level mismatch handling: keep the larger value
        if (count > expectedMessages) {
            expectedMessages = count;
        }
    }

    /**
     * Indicate if the request is completed.
     * <br>
     * The request is considered complete if the number of received messages matches
     * the expected number of messages.
     * @return true, if all messages have been received
     */
    public boolean hasReceivedAllExpectedMessages() {
        return expectedMessages != null && receivedMessages >= expectedMessages;
    }
}
