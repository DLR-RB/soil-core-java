package soil.messaging;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.encoding.MessageEncoding;
import soil.framing.FrameConnection;
import soil.framing.FrameReceiver;
import soil.log.Logger;
import soil.log.NoLogger;
import soil.utils.Actor;

/**
 * Apply an encoding to a binary connection to create a message-based connection.
 * <br>
 * DecodedConnection extends Actor, so the life cycle of each object must be properly managed.
 * Call shutdown() or close() before releasing each object, to release the actor resources and prevent resource leakage.
 */
public class DecodedConnection extends Actor implements FrameReceiver, MessageConnection {

    private final MessageEncoding encoding;
    private final FrameConnection connection;

    private volatile @Nullable MessageReceiver receiver;

    private volatile boolean didWarnAboutMissingReceiver = false;

    private @NotNull Logger log;

    /**
     * Wrap a binary connection with an encoding.
     *
     * @param connection The binary connection to apply the encoding to
     * @param encoding   The encoding used for the binary connection
     */
    public DecodedConnection(FrameConnection connection, MessageEncoding encoding) {
        this(connection, encoding, null);
    }

    /**
     * Wrap a binary connection with an encoding.
     *
     * @param connection The binary connection to apply the encoding to
     * @param encoding   The encoding used for the binary connection
     * @param logger The logger to process errors from encoding
     */
    public DecodedConnection(FrameConnection connection, MessageEncoding encoding, @Nullable Logger logger) {
        this.connection = connection;
        this.encoding = encoding;
        setLogger(logger);

        // Set this object as the receiver for frames
        connection.setReceiver(this).join();
    }

    /**
     * Set the logger to receive encoding issues
     * @param logger The logger to use for future messages
     */
    public void setLogger(@Nullable Logger logger) {
        if (logger != null) {
            this.log = logger;
        } else {
            this.log = NoLogger.get();
        }
    }

    /**
     * Process binary messages received over the connection.
     * <br>
     * Attempts to decode the message contained in the data and forwards it to the message receiver.
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(byte @NotNull [] data) {
        return run(() -> {
            MessageReceiver localReceiver = receiver; // read once to avoid race
            if (localReceiver == null) {
                if (didWarnAboutMissingReceiver) {
                    log.warn("No receiver");
                }
                return;
            }
            didWarnAboutMissingReceiver = false;
            Message message;
            try {
                message = encoding.decode(data);
            } catch (Exception e) {
                log.error("Failed to decode: " + e);
                String json = new String(data, StandardCharsets.UTF_8);
                log.error("Message: " + json);
                return;
            }
            localReceiver.accept(message).join();
        });
    }

    // MARK: MessageConnection

    /**
     * Send a message over the connection asynchronously.
     *
     * @param message The message to transmit
     * @return CompletableFuture representing the send operation
     */
    @Override
    public @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        return run(() -> {
            byte[] data;
            try {
                data = encoding.encode(message);
            } catch (Exception e) {
                log.error("Failed to encode: " + e);
                return;
            }

            connection.send(data).join();
        });
    }

    /**
     * Set the receiver of the messages
     * @param receiver The receiver of the messages provided by this distributor
     * @return A future that completes when the receiver has been set
     */
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable MessageReceiver receiver) {
        return run(() -> { this.receiver = receiver; });
    }

    /**
     * Get the current receiver of the messages
     * @return The future that provides the current receiver
     */
    public @NotNull CompletableFuture<@Nullable MessageReceiver> getReceiver() {
        return run(() -> this.receiver);
    }

    // MARK: Connection

    @Override
    public void close() {
        connection.close();
        shutdown();
    }

    @Override
    public boolean isOpen() {
        return connection.isOpen();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        connection.onClose(callback);
    }

    // MARK: Equatable

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o instanceof DecodedConnection other) {
            return other.encoding.equals(encoding) && other.connection.equals(connection);
        }
        return false;
    }
}
