package de.dlr.soil.encoding;

import java.io.IOException;
import org.jetbrains.annotations.NotNull;

import de.dlr.soil.messaging.Message;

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
    byte @NotNull [] encode(@NotNull Message message) throws IOException;

    /**
     * Extract a message from binary data.
     *
     * @param data The encoded message
     * @return The decoded message
     * @throws IOException If the message could not be decoded
     */
    @NotNull Message decode(byte @NotNull [] data) throws IOException;
}
