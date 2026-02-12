package soil.stream;

import java.util.List;

/**
 * A type that provides framing for binary data streams.
 */
public interface StreamFraming {

    /**
     * Add framing information to an encoded message,
     * to make it suitable for transmission over a binary stream.
     *
     * @param message The encoded message
     * @return The encoded message with framing added
     * @throws Exception If the framing information could not be added
     */
    byte[] encodeForStream(byte[] message);

    /**
     * Extract frames with encoded messages from binary stream data.
     *
     * @param data The new data from the binary stream
     * @return The list of messages extracted
     * @throws Exception If the frame decoding fails
     */
    List<byte[]> processStreamBytes(byte[] data);
}
