package soil.stream;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.Nullable;

import soil.transport.EncodedMessageConnection;
import soil.transport.EncodedMessageReceiver;

/**
 * Apply framing to a binary stream connection to create an encoded message connection.
 */
public class DecodedStream implements StreamReceiver, EncodedMessageConnection {

    private final StreamFraming framing;
    private final StreamConnection stream;

    // Receiver can be null; volatile for thread safety
    private volatile EncodedMessageReceiver receiver;

    /**
     * Wrap a binary stream with framing.
     *
     * @param stream  The binary stream to apply the framing to
     * @param framing The framing used for the stream
     */
    public DecodedStream(StreamConnection stream, StreamFraming framing) {
        this.framing = framing;
        this.stream = stream;

        // Set this object as the receiver for stream bytes
        stream.setReceiver(this);
    }

    /**
     * Send a message over the stream asynchronously.
     *
     * @param message The encoded message to transmit
     * @return CompletableFuture representing the send operation
     */
    private CompletableFuture<Void> sendBytes(byte[] message) {
        return CompletableFuture.runAsync(() -> {
            byte[] framedBytes;
            try {
                // Encode the message for the stream (blocking call emulated in virtual thread)
                framedBytes = framing.encodeForStream(message);
            } catch (Exception e) {
                // TODO: propagate or log error
                return;
            }

            // Send the framed bytes over the underlying stream
            stream.send(framedBytes).join();
        });
    }

    // MARK: StreamReceiver

    @Override
    public void didReceive(byte[] bytes) {
        List<byte[]> messages;
        try {
            // Extract messages from the incoming stream bytes
            messages = framing.processStreamBytes(bytes);
        } catch (Exception e) {
            System.out.println("DecodedStream: Failed to process bytes with framing: " + e);
            // TODO: propagate or log error
            return;
        }

        if (messages.isEmpty()) {
            return;
        }

        EncodedMessageReceiver localReceiver = receiver;
        if (localReceiver == null) {
            return;
        }

        // Forward each decoded message to the receiver
        for (byte[] msg : messages) {
            localReceiver.didReceive(msg);
        }
    }

    // MARK: EncodedMessageConnection

    @Override
    public CompletableFuture<Void> send(byte[] message) {
        return sendBytes(message);
    }

    @Override
    public void setReceiver(EncodedMessageReceiver receiver) {
        this.receiver = receiver;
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
    }
}
