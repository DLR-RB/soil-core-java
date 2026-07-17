package soil.connection;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Distributor;
import soil.components.Receiver;
import soil.components.Storage;
import soil.primitives.Message;
import soil.primitives.MessageType;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.transport.MessageConnection;
import soil.transport.MessageReceiver;

/**
 * Encapsulate a remote component that provides storage to treat it like local storage.
 */
public class RemoteStorage implements MessageReceiver, Storage, Distributor {

    private final MessageConnection connection;
    private final RemoteDataRequests requests;
    private final Duration requestTimeout;

    /** The ID counter for requests, incremented for each new request. */
    private final AtomicInteger lastRequestId = new AtomicInteger(0);

    public RemoteStorage(MessageConnection connection, Duration requestTimeout) {
        this.connection = connection;
        this.requests = new RemoteDataRequests();
        this.requestTimeout = requestTimeout;

        // Register to receive messages from the remote component
        connection.setReceiver(this).join();
    }

    public RemoteStorage(MessageConnection connection) {
        this(connection, Duration.ofSeconds(30));
    }

    /**
     * Set the receiver for data received by the remote that was not requested
     *
     * @param receiver The receiver of the data coming in over this connection
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable Receiver receiver) {
        return requests.setReceiver(receiver);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable Receiver> getReceiver() {
        return requests.getReceiver();
    }

    /**
     * Access the underlying connection.
     * @return The stored message connection where the observable is connected
     */
    public MessageConnection getConnection() {
        return connection;
    }

    private long nextRequestId() {
        return lastRequestId.incrementAndGet();
    }

    private void send(Message message) {
        connection.send(message);
    }

    private CompletableFuture<Void> startRequestTimeout(long id) {
        return CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(requestTimeout.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            reachedTimeout(id);
        });
    }

    private void reachedTimeout(long id) {
        requests.cancel(id);
    }

    // MARK: MessageReceiver

    @Override
    public CompletableFuture<Void> accept(Message message) {
        if (message.type() == MessageType.DATA) {
            requests.didReceive(message);
        }
        // Other message types (request, deletionRequest, subscription...) are ignored
        return CompletableFuture.completedFuture(null);
    }

    // MARK: Storage

    @Override
    public CompletableFuture<Void> accept(List<Sample> samples, Path path) {
        return connection.accept(samples, path);
    }

    @Override
    public CompletableFuture<Void> accept(SampleTree tree, Path path) {
        return connection.accept(tree, path);
    }

    @Override
    public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limitPerNode) {
        long id = nextRequestId();

        CompletableFuture<Void> timeoutTask = startRequestTimeout(id);

        CompletableFuture<SampleTree> future = new CompletableFuture<>();
        DataRequest request = new DataRequest(path, start, end, depth, limitPerNode, future, timeoutTask);
        requests.add(id, request);

        // Send request message to remote
        send(Message.request(path, start, end, limitPerNode, depth, id));
        return future;
    }

    @Override
    public CompletableFuture<Void> delete(Path path, Instant start, Instant end, Long depth) {
        Message message = Message.delete(path, start, end, depth, null);
        return connection.send(message);
    }
}
