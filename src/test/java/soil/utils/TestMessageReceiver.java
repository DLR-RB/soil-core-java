package soil.utils;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Message;
import soil.transport.MessageReceiver;


public class TestMessageReceiver extends Actor implements MessageReceiver {

    private int count = 0;

    @Override
    public @NotNull CompletableFuture<Void> didReceive(Message message) {
        return run(() -> { count += 1; } );
    }

    public CompletableFuture<Integer> getCount() {
        return run(() -> count);
    }
}