package soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import soil.components.ObservableStorage;
import soil.components.Storage;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Expose an observable storage over a connection.
 *
 * Internally hosts both HostedObservable and HostedStorage and
 * dispatches incoming messages to the correct component.
 */
public class HostedObservableStorage implements MessageReceiver, Storage {

    private final HostedObservable observable;
    private final HostedStorage storage;

    /**
     * Host an observable storage over a connection.
     *
     * @param observable The observable storage to expose (must implement both Observable & Storage)
     * @param connection The connection over which the storage should be exposed
     */
    public HostedObservableStorage(ObservableStorage observable, MessageConnection connection) {
        this.observable = new HostedObservable(observable, connection);
        this.storage = new HostedStorage(observable, connection);

        // Receive messages in this class and redistribute
        connection.setReceiver(this);
    }

    /** Returns the number of subscriptions currently registered by the component. */
    public int numberOfSubscriptions() {
        return observable.numberOfSubscriptions();
    }

    // ---------------- MessageReceiver ----------------

    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        return switch (message.type()) {
            case DATA, REQUEST, DELETION_REQUEST -> storage.didReceive(message);
            case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_EXCLUSION, SUBSCRIPTION_DELETION ->
                observable.didReceive(message);
        };
    }

    // ---------------- Storage ----------------

    @Override
    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        return storage.receive(samples, path);
    }

    @Override
    public CompletableFuture<Void> receive(SampleTree tree, Path path) {
        return storage.receive(tree, path);
    }

    @Override
    public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        return storage.delete(path, start, end, depth);
    }
}
