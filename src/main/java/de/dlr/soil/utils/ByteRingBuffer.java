package de.dlr.soil.utils;

import java.io.IOException;
import java.io.InputStream;

/**
 * A buffer that implements a FIFO using a fixed size array.
 */
public class ByteRingBuffer implements ReadableBuffer {

    /** The array holding the bytes */
    private final byte[] buffer;

    /** The index into the buffer where the next byte is read */
    private int head = 0;

    /** The index into the buffer where the next byte is written */
    private int tail = 0;

    /** The number of bytes currently in the buffer */
    private int size = 0;

    /** Slices share the storage of the original buffer, so they must not be written to */
    private boolean readOnly = false;

    /** The total capacity of the buffer. */
    public final int capacity;

    /**
     * Create a new buffer with a given capacity.
     * @param capacity The maximum number of bytes to store in the buffer.
     */
    public ByteRingBuffer(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be positive");
        this.buffer = new byte[capacity];
        this.capacity = capacity;
    }

    /**
     * Create a read-only slice of a buffer.
     * The slice shares the storage of the original buffer.
     * @param buffer The original buffer with the data
     * @param head The current pointer to head
     * @param size The number of bytes in the slice
     */
    public ByteRingBuffer(byte[] buffer, int head, int size) {
        this.buffer = buffer;
        this.head = head;
        this.size = size;
        this.capacity = buffer.length;
        this.tail = (head + size) % buffer.length;
        this.readOnly = true;
    }

    /**
     * The number of bytes currently in the buffer
     * @return The number of bytes available to read
     */
    public int available() {
        return size;
    }

    /**
     * Check if the buffer contains a number of bytes
     * @param count The number of bytes needed
     * @return true, if the buffer contains at least 'count' bytes
     */
    public boolean hasBytes(int count) {
        return size >= count;
    }

    /**
     * Check if the buffer is full
     * @return true, if the buffer is full
     */
    public boolean isFull() {
        return size == buffer.length;
    }

    /**
     * Check if the buffer contains at least one byte
     * @return true, if the buffer is not empty
     */
    public boolean hasData() {
        return size != 0;
    }

    /**
     * Check if the buffer is empty
     * @return true, if the buffer contains no readable bytes
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * The number of bytes that can still be written to the buffer until it is full.
     * @return The number of bytes that can be added
     */
    public int remainingCapacity() {
        return capacity - size;
    }

    /**
     * Copy an array to the buffer.
     * The function only copies as many bytes as will fit in the buffer.
     *
     * @param data The buffer from which to copy the data
     * @return The number of bytes copied to the buffer, may be less than 'data.length'
     */
    public int add(byte[] data) {
        return add(data, 0, data.length);
    }

    /**
     * Add data to the buffer.
     * The function only copies as many bytes as will fit in the buffer.
     *
     * @param data The buffer from which to copy the data
     * @param offset The offset from where to read from data
     * @param length The number of bytes to copy
     * @return The number of bytes copied to the buffer, may be less than 'length'
     */
    public int add(byte[] data, int offset, int length) {
        checkWritable();
        // Copy only as many bytes as will fit
        length = Math.min(length, remainingCapacity());
        if (length == 0) {
            return 0;
        }
        if (data == null) {
            throw new IllegalArgumentException("Data is null");
        }
        if (offset < 0 || length < 0 || offset + length > data.length) {
            throw new IndexOutOfBoundsException();
        }

        // Copy the first slice of data, at most to the end of the internal buffer
        int firstBytesToWrite = Math.min(length, capacity - tail);
        System.arraycopy(data, offset, buffer, tail, firstBytesToWrite);
        tail = (tail + firstBytesToWrite) % capacity; // advance by what we actually wrote
        size += firstBytesToWrite;

        if (firstBytesToWrite == length) {
            return firstBytesToWrite;
        }

        // Copy second portion (wrap-around) starting at current tail (should be 0 here, but don't assume)
        int secondBytesToWrite = length - firstBytesToWrite;
        System.arraycopy(data, offset + firstBytesToWrite, buffer, tail, secondBytesToWrite);
        tail = (tail + secondBytesToWrite) % capacity;
        size += secondBytesToWrite;
        return length;
    }

    /**
     * Read new bytes from an input stream.
     * @param stream The input stream from which to read
     * @return The number of bytes read, -1 if the stream was closed without reading data
     * @throws IOException if reading from the input stream fails
     */
    public int readFromStream(InputStream stream) throws IOException {
        checkWritable();
        // First read until the end of the buffer
        int bytesToRead = Math.min(remainingCapacity(), capacity - tail);
        int bytesRead = 0;
        if (bytesToRead != 0) {
            bytesRead = stream.read(buffer, tail, bytesToRead);

            if (bytesRead <= 0) {
                return bytesRead;
            }
            tail = (tail + bytesRead) % capacity;
            size += bytesRead;
            if (bytesRead < bytesToRead) {
                return bytesRead; // No more bytes for now
            }
        }
        bytesToRead = remainingCapacity();
        if (bytesToRead == 0) {
            return bytesRead;
        }

        int moreBytesRead;

        try {
            moreBytesRead = stream.read(buffer, tail, bytesToRead);
        } catch (IOException e) {
            // We've added bytes already, so indicate this, even though the stream is closed
            return bytesRead;
        }
        if (moreBytesRead <= 0) {
            // We've added bytes already, so indicate this, even though the stream is closed
            return bytesRead;
        }
        tail = (tail + moreBytesRead) % capacity; // be robust even if assumptions change
        size += moreBytesRead;
        return bytesRead + moreBytesRead;
    }

    // MARK: Removing data

    /**
     * Read the next byte from the buffer.
     * @throws IllegalStateException if the buffer is empty.
     * @return The next byte
     */
    public byte nextByte() {
        if (isEmpty()) throw new IllegalStateException("Buffer is empty");
        byte b = buffer[head];
        head = (head + 1) % buffer.length;
        size--;
        return b;
    }

    /**
     * Check a bytes at an offset without advancing the buffer.
     * @param offset The offset from the start of the contained bytes.
     * @throws IllegalArgumentException if the offset is larger than the available bytes.
     * @return The byte at the offset
     */
    public byte peek(int offset) throws IllegalArgumentException {
        if (offset < 0 || offset >= size) {
            throw new IllegalArgumentException("Peek at offset " + offset + " with only " + size + " available bytes");
        }
        int index = (head + offset) % capacity;
        return buffer[index];
    }

    /**
     * Fill a destination array with bytes removed from the buffer
     * @param dst The array to fill
     * @return The number of bytes copied
     */
    public int remove(byte[] dst) {
        return remove(dst, 0, dst.length);
    }

    /**
     * Remove a number of bytes and read them into the destination
     * @param dst The destination array
     * @param offset The offset into the destination array
     * @param length The number of bytes to read
     * @return The number of bytes read
     */
    public int remove(byte[] dst, int offset, int length) {
        // Read only as many bytes as available
        length = Math.min(length, available());
        if (length == 0) {
            return 0;
        }
        if (dst == null) {
            throw new IllegalArgumentException("Destination is null");
        }
        if (offset < 0 || length < 0 || offset + length > dst.length) {
            throw new IndexOutOfBoundsException();
        }

        int firstBytesToRead = Math.min(length, capacity - head);
        System.arraycopy(buffer, head, dst, offset, firstBytesToRead);
        head = (head + firstBytesToRead) % capacity; // advance by what we actually read
        size -= firstBytesToRead;

        if (firstBytesToRead == length) {
            return firstBytesToRead;
        }

        int secondBytesToRead = length - firstBytesToRead;
        System.arraycopy(buffer, head, dst, offset + firstBytesToRead, secondBytesToRead);
        head = (head + secondBytesToRead) % capacity;
        size -= secondBytesToRead;
        return length;
    }

    /**
     * Discard the specified number of bytes from the beginning of the buffer.
     * @param count The number of bytes to discard.
     */
    public void discard(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Can't discard a negative number of bytes");
        }
        if (count >= size) {
            clear();
            return;
        }
        head = (head + count) % capacity;
        size -= count;
    }

    /**
     * Read a number of bytes from the buffer.
     * @param count The number of bytes to read.
     * @return The bytes, or null, if not enough bytes are available.
     */
    public byte[] readBytes(int count) {
        if (count > size) {
            return null;
        }
        byte[] result = new byte[count];
        remove(result);
        return result;
    }

    /**
     * Read all remaining bytes.
     * @return The remaining bytes from the buffer.
     */
    public byte[] remainingBytes() {
        byte[] result = new byte[available()];
        remove(result);
        return result;
    }

    private void checkWritable() {
        if (readOnly) {
            throw new UnsupportedOperationException("Slices of a ring buffer are read-only");
        }
    }

    /**
     * Remove all data from the buffer
     */
    public void clear() {
        head = 0;
        tail = 0;
        size = 0;
    }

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
    public ReadableBuffer readSlice(int size) {
        size = Math.min(size, available());

        ByteRingBuffer slice = new ByteRingBuffer(buffer, head, size);
        this.size -= size;
        this.head = (this.head + size) % capacity; // wrap correctly
        return slice;
    }

    /**
     * Find the first occurrence of the sequence in the buffer.
     *
     * @param sequence The byte sequence to find
     * @return The offset of the first byte of the sync sequence, or -1 if not found
     */
    public int findSequence(byte[] sequence) {
        int available = available();
        int sequenceLength = sequence.length;

        if (sequenceLength == 0 || available < sequenceLength) {
            return -1;
        }

        // Loop over the buffer
        for (int i = 0; i <= available - sequenceLength; i++) {
            boolean match = true;
            for (int j = 0; j < sequenceLength; j++) {
                // Peek, but don't check size, since we know it's in bounds
                int index = (head + i + j) % capacity;
                if (buffer[index] != sequence[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return i;
            }
        }

        // No match found
        return -1;
    }

}
