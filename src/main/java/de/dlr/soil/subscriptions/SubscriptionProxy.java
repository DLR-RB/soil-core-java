package de.dlr.soil.subscriptions;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Observable;
import de.dlr.soil.components.Receiver;

import java.util.concurrent.CompletableFuture;

/**
 * A component that provides multiple observable subscriptions
 * that are combined into a rule set for a single observable
 */
public class SubscriptionProxy {

    private final SubscriptionManager manager;

    /**
     * Create a proxy for an observable to manage multiple independent subscriptions
     * @param observed The wrapped observable
     */
    public SubscriptionProxy(Observable observed) {
        this.manager = new SubscriptionManager(observed);
    }

    /**
     * Create a new subscription with a receiver
     * @param receiver The receiver of the subscription data
     * @return The subscription to manage the rules
     */
    public Subscription createSubscription(@Nullable Receiver receiver) {
        return manager.createSubscription(receiver);
    }

    /**
     * Remove a subscription from the manager
     * @param subscription The subscription to remove
     * @return A future to wait for completion of the updated rules
     */
    public @NotNull CompletableFuture<Void> removeSubscription(@NotNull Subscription subscription) {
        return manager.removeSubscription(subscription);
    }
}

