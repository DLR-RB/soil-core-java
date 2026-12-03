package de.dlr.soil.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;

/**
 * Holds data that arrives before a receiver is available, so that it can be delivered once a receiver is set.
 * <br>
 * The transport layer is assumed to deliver all messages, so data that is received while the layers of a
 * connection are still being attached (e.g. on a server, where the client may already send messages) must not be lost.
 * The buffer is limited, so that a connection without a receiver can't exhaust the memory.
 * <br>
 * Not thread-safe, the owner must synchronize access (e.g. by using an actor).
 */
public final class PendingBuffer {

    /** The default maximum number of bytes to hold */
    public static final int DEFAULT_LIMIT = 1 << 20;

    private final int limit;
    private final List<byte[]> pending = new ArrayList<>();
    private long pendingBytes = 0;

    /**
     * Create a buffer with the default limit of 1 MiB
     */
    public PendingBuffer() {
        this(DEFAULT_LIMIT);
    }

    /**
     * Create a buffer.
     * @param limit The maximum number of bytes to hold
     */
    public PendingBuffer(int limit) {
        this.limit = limit;
    }

    /**
     * Add data to the buffer.
     * @param data The data to hold until it is delivered
     * @return `true`, if the data was added, `false` if it was dropped because the limit would be exceeded
     */
    public boolean add(byte @NotNull [] data) {
        if (pendingBytes + data.length > limit) {
            return false;
        }
        pending.add(data);
        pendingBytes += data.length;
        return true;
    }

    /**
     * Remove all data from the buffer, and pass it to a consumer in the order of reception.
     * @param consumer The consumer of the data
     */
    public void drain(@NotNull Consumer<byte[]> consumer) {
        List<byte[]> data = new ArrayList<>(pending);
        pending.clear();
        pendingBytes = 0;
        for (byte[] element : data) {
            consumer.accept(element);
        }
    }
}
