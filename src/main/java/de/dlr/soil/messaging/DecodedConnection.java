package de.dlr.soil.messaging;

import java.util.HexFormat;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.FrameReceiver;
import de.dlr.soil.log.Logger;
import de.dlr.soil.log.NoLogger;
import de.dlr.soil.utils.Actor;
import de.dlr.soil.utils.PendingBuffer;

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

    /** Frames received before a receiver was set, only accessed on the actor */
    private final PendingBuffer pendingFrames = new PendingBuffer();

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
     * Decode a received frame and forward the message to the receiver.
     * <br>
     * Messages are forwarded in the order of reception. The actor doesn't wait for the receiver to process
     * the message, so that the receiver can send messages over this connection while processing.
     * @param data The received frame
     * @return A future that completes when the receiver has processed the message
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(byte @NotNull [] data) {
        return run(() -> decodeAndForward(data)).thenCompose(future -> future);
    }

    private @NotNull CompletableFuture<Void> decodeAndForward(byte @NotNull [] data) {
        MessageReceiver localReceiver = receiver; // read once to avoid race
        if (localReceiver == null) {
            // Keep the frames until a receiver is set, they may be sent while the connection is set up
            if (!pendingFrames.add(data) && !didWarnAboutMissingReceiver) {
                log.warn("No receiver for received messages, discarding data");
                didWarnAboutMissingReceiver = true;
            }
            return CompletableFuture.completedFuture(null);
        }
        didWarnAboutMissingReceiver = false;
        return decodeAndForward(data, localReceiver);
    }

    private @NotNull CompletableFuture<Void> decodeAndForward(byte @NotNull [] data, @NotNull MessageReceiver localReceiver) {
        Message message;
        try {
            message = encoding.decode(data);
        } catch (Exception e) {
            log.error("Failed to decode message of " + data.length + " bytes: " + e.getMessage()
                    + " (start: " + preview(data) + ")");
            return CompletableFuture.completedFuture(null);
        }
        return localReceiver.accept(message);
    }

    private static String preview(byte[] data) {
        int length = Math.min(data.length, 32);
        return HexFormat.of().formatHex(data, 0, length) + (length < data.length ? "..." : "");
    }

    // MARK: MessageConnection

    /**
     * Encode and send a message over the connection.
     * @param message The message to send
     * @return A future that completes when the message was passed to the underlying connection,
     * or completes exceptionally if the message can't be encoded or sent.
     */
    @Override
    public @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        // Encode on the actor to preserve the order of messages, but don't block it while sending
        return run(() -> {
            byte[] data;
            try {
                data = encoding.encode(message);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
            return connection.send(data);
        }).thenCompose(future -> future)
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        log.error("Failed to send message: " + error);
                    }
                });
    }

    /**
     * Set the receiver of the messages
     * @param receiver The receiver of the messages provided by this distributor
     * @return A future that completes when the receiver has been set
     */
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable MessageReceiver receiver) {
        return run(() -> {
            this.receiver = receiver;
            if (receiver != null) {
                // Deliver the messages that were received before the receiver was set, in order of reception
                pendingFrames.drain(data -> decodeAndForward(data, receiver).exceptionally(error -> {
                    log.error("Failed to process received message: " + error);
                    return null;
                }));
            }
        });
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

    @Override
    public int hashCode() {
        return Objects.hash(encoding, connection);
    }
}
