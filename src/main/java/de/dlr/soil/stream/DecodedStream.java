package de.dlr.soil.stream;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.FrameReceiver;
import de.dlr.soil.framing.StreamFraming;
import de.dlr.soil.log.Logger;
import de.dlr.soil.log.NoLogger;
import de.dlr.soil.utils.Actor;
import de.dlr.soil.utils.PendingBuffer;

/**
 * Apply framing to a binary stream connection to create a frame connection.
 * <br>
 * DecodedStream extends Actor, so the life cycle of each object must be properly managed.
 * Call shutdown() or close() before releasing each object, to release the actor resources and prevent resource leakage.
 */
public class DecodedStream extends Actor implements StreamReceiver, FrameConnection {

    private final StreamFraming framing;
    private final StreamConnection stream;

    private final @NotNull Logger log;

    // Receiver can be null; volatile for thread safety
    private volatile FrameReceiver receiver;

    /** Frames received before a receiver was set, only accessed on the actor */
    private final PendingBuffer pendingFrames = new PendingBuffer();

    /**
     * Wrap a binary stream with framing.
     *
     * @param stream  The binary stream to apply the framing to
     * @param framing The framing used for the stream
     */
    public DecodedStream(StreamConnection stream, StreamFraming framing) {
        this(stream, framing, null);
    }

    /**
     * Wrap a binary stream with framing.
     *
     * @param stream  The binary stream to apply the framing to
     * @param framing The framing used for the stream
     * @param logger The logger to use for errors
     */
    public DecodedStream(StreamConnection stream, StreamFraming framing, @Nullable Logger logger) {
        this.framing = framing;
        this.stream = stream;
        if  (logger == null) {
            this.log = NoLogger.get();
        } else {
            this.log = logger;
        }

        // Set this object as the receiver for stream bytes
        stream.setReceiver(this).join();
    }

    /**
     * Send a message over the stream asynchronously.
     *
     * @param message The frame to transmit
     * @return CompletableFuture representing the send operation
     */
    private CompletableFuture<Void> sendBytes(byte[] message) {
        // Frame on the actor to preserve the order, but don't block the actor while sending.
        // Framing errors (e.g. payloads that are too large) are reported through the future.
        return run(() -> stream.send(framing.encodeForStream(message))).thenCompose(future -> future)
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        log.error("Failed to send frame: " + error);
                    }
                });
    }

    // MARK: StreamReceiver

    @Override
    public void accept(byte @NotNull [] bytes) {
        run(() -> {
            List<byte[]> messages;
            try {
                // Extract messages from the incoming stream bytes
                messages = framing.processStreamBytes(bytes);
            } catch (Exception e) {
                log.error("DecodedStream: Failed to process bytes with framing: " + e);
                return;
            }

            if (messages.isEmpty()) {
                return;
            }

            FrameReceiver localReceiver = receiver;
            for (byte[] msg : messages) {
                if (localReceiver == null) {
                    // Keep the frames until a receiver is set, they may be sent while the connection is set up
                    if (!pendingFrames.add(msg)) {
                        log.warn("No receiver set, discarding frame of " + msg.length + " bytes");
                    }
                    continue;
                }
                forward(localReceiver, msg);
            }
        });
    }

    /** Forward a decoded frame to the receiver */
    private void forward(@NotNull FrameReceiver localReceiver, byte @NotNull [] frame) {
        localReceiver.accept(frame).whenComplete((ignored, error) -> {
            if (error != null) {
                log.error("Failed to process received frame: " + error);
            }
        });
    }

    // MARK: FrameConnection

    @Override
    public @NotNull CompletableFuture<Void> send(byte @NotNull [] message) {
        return sendBytes(message);
    }

    // MARK: FrameDistributor

    /**
     * Set the receiver for frames from this connection.
     *
     * @param receiver The receiver of the frames coming in over this connection
     * @return A CompletableFuture that completes when the receiver has been set
     */
    @Override
    public @NotNull CompletableFuture<Void> setReceiver(FrameReceiver receiver) {
        return run(() -> {
            this.receiver = receiver;
            if (receiver != null) {
                // Deliver the frames that were received before the receiver was set, in order of reception
                pendingFrames.drain(frame -> forward(receiver, frame));
            }
        });
    }

    /**
     * Get the current receiver of frames
     * @return The current receiver
     */
    @Override
    public @NotNull CompletableFuture<@Nullable FrameReceiver> getReceiver() {
        return run(() -> receiver);
    }

    // MARK: Connection

    @Override
    public boolean isOpen() {
        return stream.isOpen();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        stream.onClose(callback);
    }

    @Override
    public void close() {
        stream.close();
        shutdown();
    }

    // MARK: Equatable

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o instanceof DecodedStream other) {
            return other.framing.equals(framing) && other.stream.equals(stream);
        }
        return false;
    }

    @Override
    public int hashCode() {
        return Objects.hash(framing, stream);
    }
}
