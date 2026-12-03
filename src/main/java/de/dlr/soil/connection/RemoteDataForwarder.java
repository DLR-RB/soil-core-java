package de.dlr.soil.connection;

import java.util.concurrent.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Distributor;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.messaging.MessageType;
import de.dlr.soil.utils.Actor;

/**
 * Forwards data received from a remote component to a receiver.
 * <br>
 * Only messages that are not responses are forwarded: Data messages without an `id`.
 * Data messages with an `id` that don't belong to an outstanding request (e.g. late responses)
 * are dropped, see Messages.md ("Handling responses").
 * <br>
 * The messages are forwarded one after the other, in the order in which they were received.
 */
public final class RemoteDataForwarder extends Actor implements MessageReceiver, Distributor {

    /**
     * Receiver ingesting updates from the remote component
     */
    private volatile Receiver receiver;

    /**
     * Create a forwarder for received data.
     * @param receiver The receiver of the data in messages
     */
    public RemoteDataForwarder(Receiver receiver) {
        this.receiver = receiver;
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
     * Process a received message
     * @param message The message to process
     * @return A future to wait for completion
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        // Messages with an id are responses, which are handled by the requests
        if (message.type() != MessageType.DATA || message.id() != null) {
            return CompletableFuture.completedFuture(null);
        }

        return run(() -> {
            Receiver current = receiver;
            if (current != null) {
                current.accept(message.tree(), message.path());
            }
        });
    }
}
