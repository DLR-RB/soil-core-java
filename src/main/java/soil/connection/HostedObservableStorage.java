package soil.connection;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.components.ObservableStorage;
import soil.components.Storage;
import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Expose an observable storage over a connection.
 *
 * Internally hosts both HostedObservable and HostedStorage and
 * dispatches incoming messages to the correct component.
 */
public class HostedObservableStorage implements MessageReceiver, Storage {

    /** The observable exposed over the connection */
    private final HostedObservable observable;

    /** The storage exposed over the connection */
    private final HostedStorage storage;

    /**
     * Host an observable storage over a connection.
     *
     * @param observable The observable storage to expose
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

    // MARK: Message Receiver

    /**
     * Process a received message.
     *
     * This function is called automatically by the connection, and should not be called manually.
     *
     * If the message is data, a request, or a deletion, then it is forwarded to the underlying storage.
     * If it is a subscription message, then it is handled by the underlying observable.
     *
     * @param message The message to receive.
     * @return A future that completes once the message
     *         has been fully processed.
     */
    @Override
    public CompletableFuture<Void> didReceive(Message message) {
        return switch (message.type()) {
            case DATA, REQUEST, DELETION_REQUEST -> storage.didReceive(message);
            case SUBSCRIPTION_INCLUSION, SUBSCRIPTION_EXCLUSION, SUBSCRIPTION_DELETION ->
                observable.didReceive(message);
        };
    }

    // MARK: Transmission

    /**
     * Send samples for a path over the connection.
     *
     * This function does not forward the data to the underlying storage.
     * It can be used to send non-observed data to the connected remote.
     *
     * @param samples the samples to send
     * @param path the path associated with the samples
     * @return A future to wait until the samples are sent.
     */
    public CompletableFuture<Void> send(@NotNull List<Sample> samples, @NotNull Path path) {
        return observable.receive(samples, path);
    }

    /**
     * Send a tree for a path over the connection.
     *
     * This function does not forward the data to the underlying storage.
     * It can be used to send non-observed data to the connected remote.
     *
     * @param tree the tree to send
     * @param path the path associated with the samples
     * @return A future to wait until the samples are sent.
     */
    public CompletableFuture<Void> send(@NotNull SampleTree tree, @NotNull Path path) {
        return observable.receive(tree, path);
    }

    /**
     * Send a value for a path over the connection.
     *
     * @param value     The value to store.
     * @param path      The path of the value.
     * @param timestamp The timestamp associated with the value.
     * @return A future to await completion
     */
    CompletableFuture<Void> send(@NotNull Value value, @NotNull Path path, @NotNull Instant timestamp) {
        return receive(new Sample(value, timestamp), path);
    }

    /**
     * Send a value for a path with the current time.
     * @param value     The value to store.
     * @param path      The path of the value.
     * @return A future to await completion
     */
    CompletableFuture<Void> send(@NotNull Value value, @NotNull Path path) {
        return receive(value, path, Instant.now());
    }

    /**
     * Send a timestamped value for a path.
     *
     * @param sample The timestamped value to store.
     * @param path   The path of the value.
     * @return A future to await completion
     */
    CompletableFuture<Void> send(@NotNull Sample sample, @NotNull Path path) {
        return receive(List.of(sample), path);
    }

    // MARK: Storage

    /**
     * Receive samples for a path.
     * Returns a future that completes when the underlying storage received the samples,
     * and the observable has checked for matching subscriptions
     *
     * @param samples the samples to store
     * @param path the path associated with the samples
     * @return A future to wait until the samples are stored and subscriptions are checked.
     */
    @Override
    public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
        // We only forward the data to the storage,
        // since the storage will forward the data to triggered subscriptions,
        // which will in turn send the data over the connection.
        return storage.receive(samples, path);
    }

    /**
     * Receive a tree of samples recursively.
     *
     * The tree is forwarded to the underlying storage,
     * and then the observable is called to inform subscribers.
     *
     * @param tree The tree to store
     * @param path The root path of the tree
     * @return A future to wait until the tree is stored and subscriptions are checked
     */
    @Override
    public CompletableFuture<Void> receive(SampleTree tree, Path path) {
        // We only forward the data to the storage,
        // since the storage will forward the data to triggered subscriptions,
        // which will in turn send the data over the connection.
        return storage.receive(tree, path);
    }

    @Override
    public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        // The hosted observable does not care about retrieval from storage
        return storage.tree(path, start, end, depth, limitPerNode);
    }

    @Override
    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        // The hosted observable does not care about deletion
        return storage.delete(path, start, end, depth);
    }
}
