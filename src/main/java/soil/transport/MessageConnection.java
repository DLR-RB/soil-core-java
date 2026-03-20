package soil.transport;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.components.Receiver;

/**
 * A connection to a component via a transport layer.
 *
 * This interface represents a bidirectional messaging connection.
 * It can both receive samples (as a Receiver) and send messages
 * over an underlying transport mechanism (e.g., sockets, IPC, etc.).
 */
public interface MessageConnection extends Receiver, Connection {

    /**
     * Send a message to the component via the underlying transport layer.
     *
     * @param message The message to send.
     * @return A transmission request that can be awaited to wait
     *         for transmission completion.
     *
     * Note:
     * The returned request only indicates that the message has been
     * transmitted over the transport layer. It does NOT guarantee
     * delivery or processing by the remote component.
     */
    @NotNull CompletableFuture<Void> send(@NotNull Message message);

    /**
     * Set the receiver for messages produced by this connection.
     *
     * Incoming messages received over the transport layer are forwarded
     * to the provided receiver.
     *
     * @param receiver The receiver of incoming messages.
     * @return A future that completes once the receiver is set.
     */
    void setReceiver(@Nullable MessageReceiver receiver);

    // ---------------------------------------------------------------------
    // Default Receiver implementation
    // ---------------------------------------------------------------------

    /**
     * Send samples over the connection.
     *
     * This is a convenience default implementation that converts
     * samples into a data message and transmits it.
     *
     * @param samples The samples to send for the path.
     * @param path    The path associated with the samples.
     * @return A request handle that can be awaited to wait until
     *         the transmission is completed.
     *
     * Note:
     * This function is not asynchronous from the caller perspective.
     * It represents a request to send data and should return as fast
     * as possible. Transmission happens asynchronously.
     */
    @Override
    default @NotNull CompletableFuture<Void> receive(@NotNull List<Sample> samples, @NotNull Path path) {
        Message message = Message.samples(samples, path);
        return send(message);
    }
}
