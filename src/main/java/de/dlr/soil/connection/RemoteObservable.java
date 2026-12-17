package de.dlr.soil.connection;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Observable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.subscriptions.SubscriptionTree;

/**
 * Connect to an observable component via a transport layer.
 */
public final class RemoteObservable implements MessageReceiver, Observable {

    private final MessageConnection connection;
    private final SubscriptionTree rules = new SubscriptionTree();
    private final boolean limitReceptionToSubscription;

    /** The receiver of remote data */
    private volatile @Nullable Receiver receiver;

    /**
     * Treat a connected remote as observable
     * @param connection The message connection that hosts the observable
     */
    public RemoteObservable(@NotNull MessageConnection connection) {
        this(connection, true);
    }

    /**
     * Treat a connected remote as observable
     * @param connection The message connection that hosts the observable
     * @param limitReceptionToSubscription Indicate if only received data matching subscriptions should be forwarded to the receiver.
     */
    public RemoteObservable(@NotNull MessageConnection connection, boolean limitReceptionToSubscription) {
        this.connection = connection;
        this.limitReceptionToSubscription = limitReceptionToSubscription;
        connection.setReceiver(this).join(); // Register to receive messages
    }

    /**
     * Access the underlying connection.
     * @return The stored message connection where the observable is connected
     */
    public MessageConnection getConnection() {
        return connection;
    }

    // MARK: Transport layer

    private void didReceiveData(@NotNull Message message) {
        if (receiver == null) {
            return;
        }
        SampleTree tree = message.tree();
        Path path = message.path();
        if (limitReceptionToSubscription) {
            distribute(tree, path);
        } else {
            receiver.accept(tree, path);
        }
    }

    private @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        return connection.send(message); // delegates to connection
    }

    // MARK: Observable

    /**
     * Set the receiver for data matching the subscription.
     *
     * @param receiver the receiver of data matching the subscription
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        this.receiver = receiver;
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Get the receiver for matching data from the remote.
     * @return The receiver, if set
     */
    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return CompletableFuture.completedFuture(receiver);
    }

    /**
     * Include a path in the subscription.
     *
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> subscribe(@NotNull Path path,@Nullable Long depth) {
        synchronized (rules) {
            rules.include(path, depth);
        }
        return send(Message.subscribe(path, depth));
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full sub-tree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> unsubscribe(@NotNull Path path, @Nullable Long depth) {
        synchronized (rules) {
            rules.exclude(path, depth);
        }
        return send(Message.unsubscribe(path, depth));
    }

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    @Override
    public @NotNull CompletableFuture<Void> deleteRules(@NotNull Path path, @Nullable Long depth) {
        synchronized (rules) {
            rules.deleteRulesAt(path, depth);
        }
        return send(Message.deleteRules(path, depth));
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    @Override
    public boolean isSubscribed(Path path) {
        synchronized (rules) {
            return rules.isSubscribed(path);
        }
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    @Override
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, @NotNull Path path) {
        synchronized (rules) {
            return rules.reduce(tree, path);
        }
    }

    // MARK: MessageReceiver

    /**
     * Process a received message.
     * <br>
     * Note: This function is called by the wrapped connection, and should not be called manually.
     *
     * @param message The message to receive.
     * @return A future that completes once the message
     *         has been fully processed.
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        switch (message.type()) {
            case DATA -> didReceiveData(message);
            case REQUEST, DELETION_REQUEST, SUBSCRIPTION_INCLUSION,
                 SUBSCRIPTION_DELETION, SUBSCRIPTION_EXCLUSION -> {
                // no-op for these types
            }
        }
        return CompletableFuture.completedFuture(null);
    }
}
