package de.dlr.soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.framing.FrameConnection;
import de.dlr.soil.framing.FrameReceiver;

/**
 * A test class that simulates a frame connection between two components.
 */
public final class BidirectionalConnection {

    public final Connection one;
    public final Connection two;

    public BidirectionalConnection() {
        one = new Connection("one");
        two = new Connection("two");

        // Connect them to each other
        one.setRemote(two);
        two.setRemote(one);
    }

    public void resetCounters() {
        one.resetCounters();
        two.resetCounters();
    }

    /**
     * A single connection endpoint.
     */
    public static class Connection implements FrameConnection, FrameReceiver {

        private FrameReceiver receiver;
        private FrameReceiver remote;

        private final AtomicInteger sentMessages = new AtomicInteger(0);
        private final AtomicInteger receivedMessages = new AtomicInteger(0);

        private boolean isOpen = true;
        @Nullable Runnable callback;

        private final String name;

        public Connection(String name) {
            this.name = name;
        }

        // MARK: FrameConnection implementation

        /**
         * Send data to the remote connection.
         */
        @Override
        public @NotNull CompletableFuture<Void> send(byte @NotNull [] data) {
            return CompletableFuture.runAsync(() -> {
                sentMessages.incrementAndGet();
                if (remote == null) {
                    System.out.println("ERROR: Bidirectional connection '" + name + "': No remote to send data");
                    return;
                }
                remote.accept(data).join();
            });
        }

        // MARK: FrameDistributor

        @Override
        public @NotNull CompletableFuture<Void> setReceiver(FrameReceiver receiver) {
            this.receiver = receiver;
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<@Nullable FrameReceiver> getReceiver() {
            return CompletableFuture.completedFuture(receiver);
        }

        // MARK: FrameReceiver implementation

        @Override
        public @NotNull CompletableFuture<Void> accept(byte @NotNull [] data) {
            return CompletableFuture.runAsync(() -> {
                receivedMessages.incrementAndGet();
                if (receiver == null) {
                    System.out.println("ERROR: Bidirectional connection '" + name + "': No receiver for data");
                    return;
                }
                receiver.accept(data).join();
            });
        }

        // MARK: Helper methods

        public void setRemote(FrameReceiver remote) {
            this.remote = remote;
        }

        public void resetCounters() {
            sentMessages.set(0);
            receivedMessages.set(0);
        }

        public int getSentMessages() {
            return sentMessages.get();
        }

        public int getReceivedMessages() {
            return receivedMessages.get();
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
