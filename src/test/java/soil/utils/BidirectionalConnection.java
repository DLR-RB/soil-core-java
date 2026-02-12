package soil.utils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import soil.transport.EncodedMessageConnection;
import soil.transport.EncodedMessageReceiver;

/**
 * A test class that simulates an encoded message connection between two components.
 */
public final class BidirectionalConnection {

    public final Connection one;
    public final Connection two;

    public BidirectionalConnection() {
        one = new Connection();
        two = new Connection();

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

        public Connection() { }


        // --------------------------
        // EncodedMessageConnection implementation
        // --------------------------

        /**
         * Send data to the remote connection.
         */
        @Override
        public CompletableFuture<Void> send(byte[] data) {
            return CompletableFuture.runAsync(() -> {
                if (remote == null) {
                    return;
                }
                remote.didReceive(data).join();
                sentMessages.incrementAndGet();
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
                if (receiver == null) {
                    return;
                }
                receiver.didReceive(data).join();
                receivedMessages.incrementAndGet();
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
    }
}
