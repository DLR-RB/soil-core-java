package soil.connection;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.NotNull;

import soil.components.Observable;
import soil.components.Receiver;
import soil.components.Subscription;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Provides access to an Observable over a transport interface.
 *
 * A hosted observable also implements the Receiver interface, sending all received messages over the connection.
 */
public class HostedObservable implements MessageReceiver, Receiver {

    /** The component being observed */
    private final @NotNull Observable observable;

    /** The connection used to expose the observable */
    private final @NotNull MessageConnection connection;

    /** Subscriptions keyed by subscription id */
    private final @NotNull Map<Long, Subscription> subscriptions = new ConcurrentHashMap<>();

    /**
     * Create a hosted observable over a connection.
     *
     * @param observable The component to expose
     * @param connection The transport connection to use
     */
    public HostedObservable(@NotNull Observable observable, @NotNull MessageConnection connection) {
        this.observable = observable;
        this.connection = connection;

        // Register to receive messages from the connection
        connection.setReceiver(this);
    }

    /**
     * Access the connection to directly send data.
     * @return The stored message connection over which the storage is hosted
     */
    public MessageConnection getConnection() {
        return connection;
    }

    // MARK: Subscription handling

    /**
     * Handle subscription messages received over the connection.
     *
     * @param request The subscription request message
     */
    private @NotNull CompletableFuture<Void> handleSubscriptionRequest(@NotNull Message request) {
        return CompletableFuture.runAsync(() -> {
            Subscription subscription = getOrCreateSubscription(request.id() != null ? request.id() : 0);
            switch (request.type()) {
                case SUBSCRIPTION_INCLUSION -> subscription.include(request.path(), request.depth());
                case SUBSCRIPTION_EXCLUSION -> subscription.exclude(request.path(), request.depth());
                case SUBSCRIPTION_DELETION -> subscription.deleteRules(request.path(), request.depth());
                default -> {
                    // Non-subscription messages are handled elsewhere
                }
            }
        });
    }

    /**
     * Get an existing subscription or create a new one.
     *
     * @param id The subscription id
     * @return The existing or newly created subscription
     */
    private @NotNull Subscription getOrCreateSubscription(long id) {
        Subscription subscription = subscriptions.get(id);
        if (subscription != null) {
            return subscription;
        }
        subscription = observable.subscribe(this);
        subscriptions.put(id, subscription);
        return subscription;
    }

    /** Returns the number of active subscriptions */
    public int numberOfSubscriptions() {
        return subscriptions.size();
    }

    // MARK: MessageReceiver

    @Override
    public @NotNull CompletableFuture<Void> didReceive(@NotNull Message message) {
        switch (message.type()) {
            case DATA, REQUEST, DELETION_REQUEST: return CompletableFuture.completedFuture(null);
            case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_EXCLUSION, SUBSCRIPTION_DELETION:
                return handleSubscriptionRequest(message);
            default:
                return CompletableFuture.completedFuture(null);
        }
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
    public @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return connection.receive(tree, path);
    }
}
