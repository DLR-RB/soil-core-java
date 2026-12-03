package de.dlr.soil.utils;

/**
 * A buffer containing bytes to read.
 */
public interface ReadableBuffer {

    /**
     * The number of bytes currently in the buffer
     * @return The number of bytes available to read
     */
    int available();

    /**
     * Check if the buffer contains a number of bytes
     * @param count The number of bytes needed
     * @return true, if the buffer contains at least 'count' bytes
     */
    boolean hasBytes(int count);

    /**
     * Check if the buffer contains at least one byte
     * @return true, if the buffer is not empty
     */
    boolean hasData();

    /**
     * Check if the buffer is empty
     * @return true, if the buffer contains no readable bytes
     */
    boolean isEmpty();

    /**
     * Read the next byte from the buffer.
     * @throws IllegalStateException if the buffer is empty.
     * @return The next byte
     */
    byte nextByte();

    /**
     * Check a bytes at an offset without advancing the buffer.
     * @param offset The offset from the start of the contained bytes.
     * @throws IllegalArgumentException if the offset is larger than the available bytes.
     * @return The byte at the offset
     */
    byte peek(int offset) throws IllegalArgumentException;

    /**
     * Fill a destination array with bytes removed from the buffer
     * @param dst The array to fill
     * @return The number of bytes copied
     */
    int remove(byte[] dst);

    /**
     * Remove a number of bytes and read them into the destination
     * @param dst The destination array
     * @param offset The offset into the destination array
     * @param length The number of bytes to read
     * @return The number of bytes read
     */
    int remove(byte[] dst, int offset, int length);

    /**
     * Read a number of bytes from the buffer.
     * @param count The number of bytes to read.
     * @return The bytes, or null, if not enough bytes are available.
     */
    byte[] readBytes(int count);

    /**
     * Discard the specified number of bytes from the beginning of the buffer.
     * @param count The number of bytes to discard.
     */
    void discard(int count);

    /**
     * Read all remaining bytes.
     * @return The remaining bytes from the buffer.
     */
    byte[] remainingBytes();

    /**
     * Remove all data from the buffer
     */
    void clear();

    /**
     * Read a slice.
     * If the number of requested bytes is larger than the available bytes,
     * then only those bytes will be available in the slice.
     * The slice will be valid until new data is added,
     * which will potentially overwrite the underlying buffer.
     * The slice is read-only, and will not modify the original buffer.
     * @param size The number of bytes to make available in the slice
     * @return The slice with the data
     */
    ReadableBuffer readSlice(int size);

    /**
     * Read a slice with all available bytes.
     * The slice will be valid until new data is added,
     * which will potentially overwrite the underlying buffer.
     * The slice is read-only, and will not modify the original buffer.
     * @return The slice with the data
     */
    default ReadableBuffer readSlice() {
        return readSlice(available());
    }
}
