package de.dlr.soil.stream;

import org.jetbrains.annotations.NotNull;

/**
 * A type that can receive bytes from a binary stream for processing.
 */
public interface StreamReceiver {

    /**
     * Process received bytes from the stream.
     * <br>
     * Each call to this function can contain an arbitrary number of bytes.
     *
     * @param bytes The received bytes to process
     */
    void accept(byte @NotNull [] bytes);
}
