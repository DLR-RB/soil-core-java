package de.dlr.soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.stream.StreamConnection;
import de.dlr.soil.stream.StreamReceiver;

/**
 * A test class that simulates a stream connection between two parties.
 */
public final class BidirectionalStream {

    public final Connection one;
    public final Connection two;

    public BidirectionalStream() {
        this.one = new Connection();
        this.two = new Connection();

        // Connect the two endpoints
        one.setRemote(two);
        two.setRemote(one);
    }

    public void resetCounters() {
        one.resetCounters();
        two.resetCounters();
    }

    /**
     * Represents one side of the stream connection.
     */
    public static final class Connection implements StreamConnection, StreamReceiver {

        private StreamReceiver receiver;
        private StreamReceiver remote;

        private final AtomicInteger sentBytes = new AtomicInteger(0);
        private final AtomicInteger receivedBytes = new AtomicInteger(0);

        private boolean isOpen = true;
        @Nullable Runnable callback;

        public Connection() { }

        public @NotNull CompletableFuture<Void> send(byte @NotNull [] bytes) {
            return CompletableFuture.runAsync(() -> {
                if (remote != null) {
                    remote.accept(bytes);
                }
                sentBytes.addAndGet(bytes.length);
            });
        }

        @Override
        public @NotNull CompletableFuture<Void> setReceiver(StreamReceiver receiver) {
            this.receiver = receiver;
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<@Nullable StreamReceiver> getReceiver() {
            return CompletableFuture.completedFuture(receiver);
        }

        void setRemote(StreamReceiver remote) {
            this.remote = remote;
        }

        @Override
        public void accept(byte @NotNull [] bytes) {
            if (receiver != null) {
                receiver.accept(bytes);
            }
            receivedBytes.addAndGet(bytes.length);
        }

        public void resetCounters() {
            sentBytes.set(0);
            receivedBytes.set(0);
        }

        public int getSentBytes() {
            return sentBytes.get();
        }

        public int getReceivedBytes() {
            return receivedBytes.get();
        }

        @Override
        public boolean isOpen() {
            return isOpen;
        }

        @Override
        public void onClose(@Nullable Runnable callback) {
            this.callback = callback;
        }

        @Override
        public void close() {
            isOpen = false;
            if (callback != null) {
                callback.run();
            }
        }
    }
}
