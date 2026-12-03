package de.dlr.soil.framing;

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
     */
    byte @NotNull [] encodeForStream(byte @NotNull [] message);

    /**
     * Extract frames with encoded messages from binary stream data.
     *
     * @param data The new data from the binary stream
     * @return The list of messages extracted
     */
    @NotNull List<byte @NotNull []> processStreamBytes(byte @NotNull [] data);
}
