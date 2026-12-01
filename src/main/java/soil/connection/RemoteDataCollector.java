package soil.connection;

import java.util.concurrent.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Distributor;
import soil.components.Receiver;
import soil.data.Path;
import soil.data.SampleTree;
import soil.messaging.Message;
import soil.messaging.MessageReceiver;
import soil.messaging.MessageType;
import soil.utils.Actor;

/**
 * Combine messages with ids into trees.
 * <br>
 * TODO: Improve timeout by extending the cancellation time as long as messages are received
 */
public final class RemoteDataCollector extends Actor implements MessageReceiver, Distributor {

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
     * @param receiver The new receiver
     * @return A future to wait for completion
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(Receiver receiver) {
        return run(() -> { this.receiver = receiver; });
    }

    /**
     * Get the receiver of incoming messages.
     * @return A future that provides the current receiver
     */
    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return run(() -> receiver);
    }

    /**
     * Create a task that times out after a while.
     */
    private ScheduledFuture<?> startBatchTimeout(long id) {
        // Handle the timeout on the actor, to prevent concurrent modifications of the batch
        return scheduler.schedule(() -> run(() -> cancelBatch(id)), batchTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Cancel an incomplete batch.
     * @param id The id of the batch
     * @return If an active batch was found and cancelled.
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
        receiver.accept(tree, path);
    }

    /**
     * Number of currently active batches
     * @return The number of active batches
     */
    @Override
    public void shutdown() {
        scheduler.shutdownNow();
        super.shutdown();
    }

    /**
     * The number of batches waiting for more messages
     * @return The number of incomplete batches
     */
    public int getNumberOfIncompleteBatches() {
        return activeBatches.size();
    }

    /**
     * Check if a batch is active
     * @param id The id of the batch
     * @return true, if a batch with the id is active
     */
    public boolean hasIncompleteBatch(Long id) {
        return activeBatches.containsKey(id);
    }

    /**
     * Process a received message
     * @param message The message to process
     * @return A future to wait for completion
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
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
        // Also forward messages with an id but without count, if they don't belong to a known batch
        // (e.g. data with a request for an acknowledgement)
        if (id == null || (message.count() == null && !activeBatches.containsKey(id))) {
            receiver.accept(message.tree(), message.path());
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
