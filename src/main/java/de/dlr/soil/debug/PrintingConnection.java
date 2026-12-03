package de.dlr.soil.debug;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.messaging.MessageReceiver;

import java.util.concurrent.CompletableFuture;

/**
 * A message connection that prints all incoming and outgoing messages
 */
public class PrintingConnection implements MessageConnection, MessageReceiver {

    private final MessageConnection connection;

    private volatile @Nullable MessageReceiver receiver;

    /**
     * Create a printing connection wrapping another connection
     * @param connection The connection to wrap
     */
    public PrintingConnection(MessageConnection connection) {
        this.connection = connection;
        connection.setReceiver(this).join();
    }

    @Override
    public @NotNull CompletableFuture<Void> send(@NotNull Message message) {
        System.out.println("Out: " + message);
        return connection.send(message);
    }

    @Override
    public boolean isOpen() {
        return connection.isOpen();
    }

    @Override
    public void onClose(@Nullable Runnable callback) {
        connection.onClose(callback);
    }

    @Override
    public void close() {
        connection.close();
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
    public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
        System.out.println("In: " + message);
        MessageReceiver r = receiver;
        if (r == null) {
            System.out.println("No receiver for message");
            return CompletableFuture.completedFuture(null);
        }
        return r.accept(message);
    }
}
