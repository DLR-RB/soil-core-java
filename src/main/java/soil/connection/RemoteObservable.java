package soil.connection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import soil.components.Observable;
import soil.components.Receiver;
import soil.components.Subscription;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.subscriptions.SubscriptionTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Connect to an observable component via a transport layer.
 */
public final class RemoteObservable implements MessageReceiver, Observable {

    private final MessageConnection connection;
    private final Map<Integer, RemoteSubscriptionData> subscriptions = new HashMap<>();
    private int lastSubscriptionId = 0;

    public RemoteObservable(MessageConnection connection) {
        this.connection = connection;
        connection.setReceiver(this); // Register to receive messages
    }

    // ------------------- Subscription ID -------------------

    private synchronized int nextSubscriptionId() {
        lastSubscriptionId += 1;
        return lastSubscriptionId;
    }

    // ------------------- Transport layer -------------------

    private void didReceiveData(Message message) {
        List<Sample> samples = message.allSamples();
        if (samples.isEmpty()) return;

        for (RemoteSubscriptionData data : subscriptions.values()) {
            if (data.rules.isSubscribed(message.path())) {
                data.receiver.receive(samples, message.path());
            }
        }
    }

    private CompletableFuture<Void> send(Message message) {
        return connection.send(message); // delegates to connection
    }

    // ------------------- Subscription management -------------------

    CompletableFuture<Void> include(Path path, Long depth, int id) {
        RemoteSubscriptionData data = subscriptions.get(id);
        if (data == null) {
            return CompletableFuture.completedFuture(null);
        }
        data.rules.include(path, depth);
        return send(Message.include(path, depth, id));
    }

    CompletableFuture<Void> exclude(Path path, Long depth, int id) {
        RemoteSubscriptionData data = subscriptions.get(id);
        if (data == null) {
            return CompletableFuture.completedFuture(null);
        }
        data.rules.exclude(path, depth);
        return send(Message.exclude(path, depth, id));
    }

    CompletableFuture<Void> deleteRules(Path path, Long depth, int id) {
        RemoteSubscriptionData data = subscriptions.get(id);
        if (data == null) {
            return CompletableFuture.completedFuture(null);
        }
        data.rules.deleteRulesAt(path, depth);
        return send(Message.deleteRules(path, depth, id));
    }

    CompletableFuture<Void> cancel(int id) {
        if (!subscriptions.containsKey(id)) {
            return CompletableFuture.completedFuture(null);
        }
        subscriptions.remove(id);
        return send(Message.deleteRules(new Path(), null, id));
    }

    // ------------------- MessageReceiver -------------------

    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        switch (message.type()) {
            case DATA -> didReceiveData(message);
            case REQUEST, DELETION_REQUEST, SUBSCRIPTION_INCLUSION,
                 SUBSCRIPTION_DELETION, SUBSCRIPTION_EXCLUSION -> {
                // no-op for these types
            }
        }
        return CompletableFuture.completedFuture(null);
    }

    // ------------------- Observable -------------------

    @Override
    public Subscription subscribe(Receiver receiver) {
        int id = nextSubscriptionId();
        RemoteSubscriptionData data = new RemoteSubscriptionData(id, receiver, this);
        subscriptions.put(id, data);
        return data.subscription;
    }

    // ------------------- RemoteSubscriptionData -------------------

    private static final class RemoteSubscriptionData {
        final Receiver receiver;
        final SubscriptionTree rules;
        final RemoteSubscription subscription;

        RemoteSubscriptionData(int id, Receiver receiver, RemoteObservable manager) {
            this.receiver = receiver;
            this.rules = new SubscriptionTree();
            this.subscription = new RemoteSubscription(id, manager);
        }
    }

    // ------------------- RemoteSubscription -------------------

    public static final class RemoteSubscription implements Subscription {
        private final int id;
        private final RemoteObservable manager;

        public RemoteSubscription(int id, RemoteObservable manager) {
            this.id = id;
            this.manager = manager;
        }

        @Override
        public CompletableFuture<Void> include(Path path, Long depth) {
            return manager.include(path, depth, id);
        }

        @Override
        public CompletableFuture<Void> exclude(Path path, Long depth) {
            return manager.exclude(path, depth, id);
        }

        @Override
        public CompletableFuture<Void> deleteRules(Path path, Long depth) {
            return manager.deleteRules(path, depth, id);
        }

        @Override
        public CompletableFuture<Void> cancel() {
            return manager.cancel(id);
        }
    }
}
