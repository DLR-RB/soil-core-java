package soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import soil.components.ObservableStorage;
import soil.components.Receiver;
import soil.components.Subscription;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Connect to a remote component that provides storage and observation.
 *
 * Internally manages a RemoteObservable and a RemoteStorage and distributes messages to both.
 */
public final class RemoteObservableStorage implements MessageReceiver, ObservableStorage {

    private final RemoteObservable observable;
    private final RemoteStorage storage;

    /**
     * Create a connection to an observable storage over a connection.
     * @param connection The connection where the component is hosted
     */
    public RemoteObservableStorage(MessageConnection connection) {
        this.observable = new RemoteObservable(connection);
        this.storage = new RemoteStorage(connection);

        // Register this object as the receiver of messages
        connection.setReceiver(this);
    }

    /**
     * Access the underlying connection.
     * @return The stored message connection where the observable is connected
     */
    public MessageConnection getConnection() {
        return storage.getConnection();
    }

    // MARK: MessageReceiver

    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        return CompletableFuture.runAsync(() -> {
            switch (message.type()) {
                case DATA -> {
                    storage.didReceive(message);
                    observable.didReceive(message);
                }
                case REQUEST, DELETION_REQUEST -> storage.didReceive(message);
                case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_DELETION, SUBSCRIPTION_EXCLUSION ->
                        observable.didReceive(message);
            }
        });
    }

    // MARK: Observable

    @Override
    public Subscription subscribe(Receiver receiver) {
        return observable.subscribe(receiver);
    }

    // MARK: Storage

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
