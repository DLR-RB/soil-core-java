package soil.components;

import org.jetbrains.annotations.NotNull;

/**
 * A component that tracks and responds to subscriptions.
 *
 * The name "Observable" indicates that changes to the component's data
 * can be monitored using subscriptions.
 *
 * Rejected terms:
 * - Broker: implies negotiating data transfer
 * - Dispatcher: implies scheduling
 * - Notifier: suggests limited client agency; "notification" implies only events
 * - Publisher: not clear that observers request which data to receive
 */
public interface Observable {

    /**
     * Create a subscription for a receiver.
     *
     * @param receiver the receiver of data matching the subscription
     * @return a CompletableFuture that completes with the created Subscription
     */
    @NotNull Subscription subscribe(Receiver receiver);
}
