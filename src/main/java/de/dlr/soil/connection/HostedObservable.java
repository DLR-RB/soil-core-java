package de.dlr.soil.connection;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Observable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;

/**
 * Provides access to an Observable over a transport interface.
 * <br>
 * A hosted observable also implements the Receiver interface, sending all received messages over the connection.
 */
public class HostedObservable implements MessageReceiver, Receiver {

    /** The component being observed */
    private final @NotNull Observable observable;

    /** The connection used to expose the observable */
    private final @NotNull MessageConnection connection;

    /**
     * Create a hosted observable over a connection.
     *
     * @param observable The component to expose
     * @param connection The transport connection to use
     */
    public HostedObservable(@NotNull Observable observable, @NotNull MessageConnection connection) {
        this(observable, connection, true);
    }

    /**
     * Create a hosted observable, optionally without becoming the receiver of the connection.
     * <br>
     * A component that dispatches messages to several hosted components must be the only receiver
     * that is ever set, since messages received before are delivered to the first receiver.
     */
    HostedObservable(@NotNull Observable observable, @NotNull MessageConnection connection, boolean registerAsReceiver) {
        this.observable = observable;
        this.connection = connection;

        if (registerAsReceiver) {
            // Register to receive messages from the connection
            connection.setReceiver(this).join();
        }
        // Forward data matching the subscriptions to the connection
        observable.setReceiver(connection).join();
    }

    /**
     * Access the connection to directly send data.
     * @return The stored message connection over which the storage is hosted
     */
    public @NotNull MessageConnection getConnection() {
        return connection;
    }

    /**
     * Access the wrapped observable
     * @return The observable exposed over the connection.
     */
    public @NotNull Observable getObservable() {
        return observable;
    }

    // MARK: Subscription handling

    /**
     * Handle subscription messages received over the connection.
     *
     * @param request The subscription request message
     */
    private @NotNull CompletableFuture<Void> handleSubscriptionRequest(@NotNull Message request) {
        return CompletableFuture.runAsync(() -> {
            switch (request.type()) {
                case SUBSCRIPTION_INCLUSION -> observable.subscribe(request.path(), request.depth());
                case SUBSCRIPTION_EXCLUSION -> observable.unsubscribe(request.path(), request.depth());
                case SUBSCRIPTION_DELETION -> observable.deleteRules(request.path(), request.depth());
                default -> { } // Non-subscription messages are handled elsewhere
            }
        });
    }

    // MARK: MessageReceiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        return switch (message.type()) {
            case DATA, REQUEST, DELETION_REQUEST -> CompletableFuture.completedFuture(null);
            case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_EXCLUSION, SUBSCRIPTION_DELETION ->
                    handleSubscriptionRequest(message);
        };
    }

    // MARK: Receiver

    /**
     * Send a tree for a path over the connection.
     *
     * This function is also called when the hosted observable produces updates for subscriptions,
     * which are linked to the hosted observable.
     *
     * @param tree the tree to send
     * @param path the path associated with the tree
     * @return A future that can be awaited for completion of the transmission
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return connection.accept(tree, path);
    }
}
