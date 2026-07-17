package soil.framing;

import java.util.List;

import org.jetbrains.annotations.NotNull;

/**
 * A type that provides framing for binary data streams.
 */
public interface StreamFraming {

    /**
     * Add framing information to an encoded message,
     * to make it suitable for transmission over a binary stream.
     *
     * @param message The encoded message
     * @return The encoded message with framing added (frame)
     * @throws Exception If the framing information could not be added
     */
    @NotNull byte[] encodeForStream(@NotNull byte[] message);

    /**
     * Extract frames with encoded messages from binary stream data.
     *
     * @param data The new data from the binary stream
     * @return The list of messages extracted
     * @throws Exception If the frame decoding fails
     */
    @NotNull List<@NotNull byte[]> processStreamBytes(@NotNull byte[] data);
}
