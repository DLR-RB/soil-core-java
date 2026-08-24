package soil.connection;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Distributor;
import soil.components.Receiver;
import soil.messaging.Message;

/**
 * Handle active requests to a remote storage component.
 */
public final class RemoteDataRequests implements Distributor {

    /** The currently active requests, indexed by their ID */
    private final ConcurrentMap<Long, DataRequest> activeRequests = new ConcurrentHashMap<>();

    /** The collector for messages received outside of requests */
    private @Nullable RemoteDataCollector collector;

    /** Create a handler to manage requests. */
    public RemoteDataRequests() {
    }

    /**
     * Stop the execution of the contained collector.
     * Call this function before releasing the object.
     * This will prevent any further data from reaching the receiver.
     */
    public void shutdown() {
        if (this.collector != null) {
            collector.shutdown();
            collector = null;
        }
    }

    /**
     * Set the receiver for data from this connection.
     *
     * @param receiver The receiver of the data coming in over this connection
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        if (receiver == null) {
            if (this.collector != null) {
                this.collector.shutdown();
                this.collector = null;
            }
            return CompletableFuture.completedFuture(null);
        }
        if (collector != null) {
            return collector.setReceiver(receiver);
        } else {
            collector = new RemoteDataCollector(receiver);
            return CompletableFuture.completedFuture(null);
        }
    }

    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        if (collector == null) {
            return CompletableFuture.completedFuture(null);
        }
        return collector.getReceiver();
    }

    /**
     * Add an active request.
     *
     * @param id      The unique request ID
     * @param request The new request
     */
    public void add(long id, @NotNull DataRequest request) {
        DataRequest previous = activeRequests.put(id, request);
        if (previous != null) {
            previous.finish();
        }
        // Note: Timeout for requests are handled by the caller.
        // Each request includes a timeout task, which will be canceled
        // when the request is completed.
        // If a timeout is reached, then cancel() will be called by the caller.
    }

    /**
     * Process a received message and update a matching request.
     *
     * @param response The message to process
     * @return true if a matching request was updated
     */
    public boolean didReceive(@NotNull Message response) {
        Long id = response.id();
        if (id == null) {
            forwardToReceiver(response);
            return false; // No request ID, ignore message
        }

        DataRequest request = activeRequests.get(id);
        if (request == null) {
            forwardToReceiver(response);
            return false; // No active request
        }

        request.update(response);

        // Remove request if completed
        if (request.hasReceivedAllExpectedMessages()) {
            activeRequests.remove(id);
            request.finish();
        }

        return true;
    }

    private void forwardToReceiver(Message message) {
        if (collector == null) {
            return;
        }
        collector.accept(message);
    }

    /**
     * Cancel an active request.
     *
     * @param id The ID of the request to cancel
     * @return true if the request was found and canceled
     */
    public boolean cancel(long id) {
         DataRequest request = activeRequests.remove(id);
        if (request == null) {
            return false; // No active request
        }

        request.finish();
        return true;
    }

    /**
     * The number of currently active requests
     * @return The number of active requests
     */
    public int numberOfRequests() {
        return activeRequests.size();
    }

    /**
     * Indicate if a request with the given ID is active.
     *
     * @param id The request ID
     * @return true if a request with the ID is active
     */
    public boolean hasRequest(long id) {
        return activeRequests.containsKey(id);
    }
}
