package soil.utils;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import soil.components.Receiver;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import soil.primitives.SubTree;


public class TestReceiver extends Actor implements Receiver {

    private int count = 0;
    private SubTree last;

    @Override
    public @NotNull CompletableFuture<Void> accept(SampleTree tree, Path path) {
        return run(() -> {
            count++;
            last = new SubTree(path, tree);
        });
    }

    public CompletableFuture<Integer> getCount() {
        return run(() -> count);
    }

    public CompletableFuture<SubTree> getLast() {
        return run(() -> last);
    }
}
