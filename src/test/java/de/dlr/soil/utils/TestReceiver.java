package de.dlr.soil.utils;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.SubTree;


public class TestReceiver extends Actor implements Receiver {

    private int count = 0;
    private SubTree<SampleTree> last;

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return run(() -> {
            count++;
            last = new SubTree<>(path, tree);
        });
    }

    public CompletableFuture<Integer> getCount() {
        return run(() -> count);
    }

    public CompletableFuture<SubTree<SampleTree>> getLast() {
        return run(() -> last);
    }

    public void reset() {
        count = 0;
        last = null;
    }
}
