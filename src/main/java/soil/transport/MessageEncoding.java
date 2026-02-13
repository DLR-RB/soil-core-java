package soil.transport;

import java.io.IOException;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Message;

/**
 * An interface to convert messages for the transport layer.
 */
public interface MessageEncoding {

    /**
     * Convert a message to binary data for transmission.
     *
     * @param message The message to encode
     * @return The binary data of the encoded message
     * @throws IOException If the message could not be encoded
     */
    @NotNull byte[] encode(@NotNull Message message) throws IOException;

    /**
     * Extract a message from binary data.
     *
     * @param data The encoded message
     * @return The decoded message
     * @throws IOException If the message could not be decoded
     */
    @NotNull Message decode(@NotNull byte[] data) throws IOException;
}
