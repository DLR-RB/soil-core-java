package de.dlr.soil.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;

/**
 * A message connection that records all sent messages,
 * and allows injecting received messages, without any encoding.
 */
public final class RecordingConnection implements MessageConnection {

    private final List<Message> sent = new ArrayList<>();
    private volatile @Nullable MessageReceiver receiver;
    private volatile boolean open = true;
    private @Nullable Runnable onClose;

    @Override
    public synchronized @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        sent.add(message);
        notifyAll();
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Deliver a message to the receiver of this connection, as if it was received from the remote.
     * @param message The message to deliver
     */
    public void receive(@NotNull Message message) {
        MessageReceiver r = receiver;
        if (r != null) {
            r.accept(message).join();
        }
    }

    /**
     * Get a copy of all sent messages.
     * @return The messages sent so far
     */
    public synchronized @NotNull List<Message> sent() {
        return new ArrayList<>(sent);
    }

    /**
     * Wait until the given number of messages has been sent.
     * @param count The number of messages to wait for
     * @return The sent messages
     */
    public synchronized @NotNull List<Message> awaitSent(int count) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (sent.size() < count) {
            long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (remaining <= 0) {
                throw new AssertionError("Expected " + count + " sent messages, got " + sent.size() + ": " + sent);
            }
            try {
                wait(remaining);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        return new ArrayList<>(sent);
    }

    @Override
    public @NotNull CompletableFuture<Void> setReceiver(@Nullable MessageReceiver receiver) {
        this.receiver = receiver;
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable MessageReceiver> getReceiver() {
        return CompletableFuture.completedFuture(receiver);
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        this.onClose = callback;
    }

    @Override
    public void close() {
        open = false;
        Runnable callback = onClose;
        if (callback != null) {
            callback.run();
        }
    }
}
