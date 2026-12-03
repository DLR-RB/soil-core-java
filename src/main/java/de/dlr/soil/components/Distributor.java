package de.dlr.soil.components;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 A distributor represents a component that transmits data without being prompted

 The name "distributor" was chosen to emphasize that the component is sending data
 that is not necessarily requested (in contrast to a `provider` or an `observable`).
 A `distributor` is not necessarily the source of the data it sends.
 Rejected terms:
 - (data) source: Not necessarily creator of data, could be a relay.
 - producer: Not necessarily creator of data, could be a relay.
 - publisher: Does not necessarily handle subscriptions.
 - dispatcher: suggests complex logic
 - notifier: suggests subscriptions
 - feed: implies continuity
 - transmitter: closest alternative name
 */
public interface Distributor {

    /**
     Set the receiver of the data
     @param receiver The receiver of the data provided by this distributor
     @return A future to wait for completion
     */
    @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver);

    /**
     Get the current receiver of the data
     @return The future that provides the current receiver
     */
    @NotNull CompletableFuture<@Nullable Receiver> getReceiver();
}
