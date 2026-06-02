package soil.connection;

import java.util.concurrent.*;

import soil.components.Receiver;
import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.storage.Actor;
import soil.transport.MessageReceiver;

/**
 * Combine messages with ids into trees.
 *
 * TODO: Improve timeout by extending the cancelation time as long as messages are received
 */
public final class RemoteDataCollector extends Actor implements MessageReceiver {

    /**
     * Timeout per batch in milliseconds
     */
    private final long batchTimeoutMillis;

    /**
     * Receiver ingesting updates from the remote component
     */
    private volatile Receiver receiver;

    /**
     * Currently tracked batches, indexed by their id
     */
    private final ConcurrentHashMap<Long, IncompleteReceivedTree> activeBatches = new ConcurrentHashMap<>();

    /**
     * Scheduler used for timeouts
     */
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    /**
     * Create a handler to manage messages with a default timeout of 60 seconds
     * @param receiver The receiver of complete data in messages
     */
    public RemoteDataCollector(Receiver receiver) {
        this(receiver, 60);
    }

    /**
     * Create a handler to manage messages.
     * @param receiver The receiver of complete data in messages
     * @param batchTimeoutSeconds The time to wait for the completion of data batches
     */
    public RemoteDataCollector(Receiver receiver, double batchTimeoutSeconds) {
        this.receiver = receiver;
        this.batchTimeoutMillis = (long) (batchTimeoutSeconds * 1_000);
    }

    /**
     * Set the receiver for data received over the connection.
     */
    public void setReceiver(Receiver receiver) {
        this.receiver = receiver;
    }

    /**
     * Get the receiver of incoming messages.
     */
    public Receiver getReceiver() {
        return receiver;
    }

    /**
     * Create a task that times out after a while.
     */
    private ScheduledFuture<?> startBatchTimeout(long id) {
        return scheduler.schedule(() -> cancelBatch(id), batchTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Cancel an incomplete batch.
     */
    private boolean cancelBatch(long id) {
        IncompleteReceivedTree batch = activeBatches.get(id);

        if (batch == null) {
            return false;
        }

        batch.finish();
        return true;
    }

    /**
     * Called when a batch completes.
     */
    private void didComplete(Long id, SampleTree tree, Path path) {
        activeBatches.remove(id);
        receiver.receive(tree, path);
    }

    /**
     * Number of currently active batches
     */
    public int getNumberOfIncompleteBatches() {
        return activeBatches.size();
    }

    /**
     * Check if a batch is active
     */
    public boolean hasIncompleteBatch(Long id) {
        return activeBatches.containsKey(id);
    }

    /**
     * Process a received message
     */
    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        if (message.type() != MessageType.DATA) {
            return CompletableFuture.completedFuture(null);
        }

        return run(() -> {
            didReceiveMessage(message);
        });
    }

    private void didReceiveMessage(Message message) {
        Long id = message.id();

        // No batch id → forward directly
        if (id == null) {
            receiver.receive(message.tree(), message.path());
            return;
        }

        IncompleteReceivedTree batch = getOrCreateBatch(id);

        batch.update(message);

        if (batch.hasReceivedAllExpectedMessages()) {
            batch.finish();
        }
    }

    /**
     * Select or create a batch for an id.
     */
    private IncompleteReceivedTree getOrCreateBatch(Long id) {

        IncompleteReceivedTree existing = activeBatches.get(id);
        if (existing != null) {
            return existing;
        }

        ScheduledFuture<?> timeoutTask = startBatchTimeout(id);

        IncompleteReceivedTree batch = new IncompleteReceivedTree(
                timeoutTask,
                (tree, path) -> didComplete(id, tree, path)
        );

        activeBatches.put(id, batch);
        return batch;
    }
}
