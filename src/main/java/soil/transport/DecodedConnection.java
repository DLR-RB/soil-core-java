package soil.transport;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.Nullable;

import soil.primitives.Message;

/**
 * Apply an encoding to a binary connection to create a message-based connection.
 */
public class DecodedConnection implements EncodedMessageReceiver, MessageConnection {

    private final MessageEncoding encoding;
    private final EncodedMessageConnection connection;

    private volatile @Nullable MessageReceiver receiver;

    /**
     * Wrap a binary connection with an encoding.
     *
     * @param connection The binary connection to apply the encoding to
     * @param encoding   The encoding used for the binary connection
     */
    public DecodedConnection(EncodedMessageConnection connection, MessageEncoding encoding) {
        this.connection = connection;
        this.encoding = encoding;

        // Set this object as the receiver for encoded messages
        connection.setReceiver(this);
    }

    /**
     * Process binary messages received over the connection.
     *
     * Attempts to decode the message contained in the data and forwards it to the message receiver.
     */
    @Override
    public CompletableFuture<Void> didReceive(byte[] data) {
        return CompletableFuture.runAsync(() -> {
            MessageReceiver localReceiver = receiver; // read once to avoid race
            if (localReceiver == null) {
                System.out.println("DecodedConnection: No receiver");
                return;
            }
            Message message;
            try {
                message = encoding.decode(data);
            } catch (Exception e) {
                // TODO: Propagate or log error
                System.out.println("DecodedConnection: Failed to decode: " + e);
                String json = new String(data, StandardCharsets.UTF_8);
                System.out.println("Message: " + json);
                return;
            }
            localReceiver.didReceive(message).join();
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
    public CompletableFuture<Void> send(Message message) {
        return CompletableFuture.runAsync(() -> {
            byte[] data;
            try {
                data = encoding.encode(message);
            } catch (Exception e) {
                // TODO: Propagate or log error
                System.out.println("DecodedConnection: Failed to encode: " + e);
                return;
            }

            connection.send(data).join();
        });
    }

    @Override
    public void setReceiver(MessageReceiver receiver) {
        this.receiver = receiver;
    }

    // MARK: Connection

    @Override
    public void close() {
        connection.close();
    }

    @Override
    public boolean isOpen() {
        return connection.isOpen();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        connection.onClose(callback);
    }
}
