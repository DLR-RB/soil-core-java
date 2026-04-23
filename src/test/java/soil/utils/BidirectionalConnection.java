package soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.Nullable;

import soil.transport.EncodedMessageConnection;
import soil.transport.EncodedMessageReceiver;

/**
 * A test class that simulates an encoded message connection between two components.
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
    public static class Connection implements EncodedMessageConnection, EncodedMessageReceiver {

        private EncodedMessageReceiver receiver;
        private EncodedMessageReceiver remote;

        private final AtomicInteger sentMessages = new AtomicInteger(0);
        private final AtomicInteger receivedMessages = new AtomicInteger(0);

        private boolean isOpen = true;
        @Nullable Runnable callback;

        private final String name;

        public Connection(String name) {
            this.name = name;
        }

        // --------------------------
        // EncodedMessageConnection implementation
        // --------------------------

        /**
         * Send data to the remote connection.
         */
        @Override
        public CompletableFuture<Void> send(byte[] data) {
            return CompletableFuture.runAsync(() -> {
                sentMessages.incrementAndGet();
                if (remote == null) {
                    System.out.println("ERROR: Bidirectional connection '" + name + "': No remote to send data");
                    return;
                }
                remote.didReceive(data).join();
            });
        }

        @Override
        public void setReceiver(EncodedMessageReceiver receiver) {
            this.receiver = receiver;
        }

        // --------------------------
        // EncodedMessageReceiver implementation
        // --------------------------

        @Override
        public CompletableFuture<Void> didReceive(byte[] data) {
            return CompletableFuture.runAsync(() -> {
                receivedMessages.incrementAndGet();
                if (receiver == null) {
                    System.out.println("ERROR: Bidirectional connection '" + name + "': No receiver for data");
                    return;
                }
                receiver.didReceive(data).join();
            });
        }

        // --------------------------
        // Helper methods
        // --------------------------
        public void setRemote(EncodedMessageReceiver remote) {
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
