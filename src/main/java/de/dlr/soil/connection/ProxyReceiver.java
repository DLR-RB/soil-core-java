package de.dlr.soil.connection;

import org.jetbrains.annotations.NotNull;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Tree;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A class that can act as a receiver and dispatch data to multiple other receivers registered for specific paths.
 * <br>
 * If a receiver is registered for a path, then it will receive all data at that path,
 * independent of other receivers assigned to sub-paths of that tree.
 */
public class ProxyReceiver implements Receiver {

    /** A tree storing the receivers for their assigned paths */
    private final Tree<Receiver> receivers;

    /**
     * Create a new proxy receiver.
     */
    public ProxyReceiver() {
        receivers = new Tree<>();
    }

    /**
     * Receive a tree of samples and forward it to the registered receivers.
     *
     * @param tree The tree to ingest
     * @param path The root path of the tree
     * @return A future to wait until the tree is processed
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return dispatch(tree, path, receivers);
    }

    private CompletableFuture<Void> dispatch(
            @NotNull SampleTree tree,
            @NotNull Path path,
            @NotNull Tree<Receiver> receivers) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        if (receivers.value != null) {
            futures.add(receivers.value.accept(tree, path));
        }

        if (!receivers.hasChildren()) {
            return allOf(futures);
        }

        // As long as the path contains components, we traverse it.
        if (!path.isEmpty()) {
            String name = path.getFirst();
            Tree<Receiver> childReceivers = receivers.getChild(name);
            if (childReceivers != null) {
                futures.add(dispatch(tree, path.dropFirst(), childReceivers));
            }
            return allOf(futures);
        }

        // The path is empty, so we traverse the tree.
        for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
            Tree<Receiver> childReceivers = receivers.getChild(entry.getKey());
            if (childReceivers == null) {
                continue;
            }
            futures.add(dispatch(entry.getValue(), Path.empty(), childReceivers));
        }
        return allOf(futures);
    }

    private static CompletableFuture<Void> allOf(List<CompletableFuture<Void>> futures) {
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    /**
     * Register a new receiver for a path.
     * <br>
     * The receiver will receive all data at the given path,
     * independent of other receivers assigned to sub-paths.
     * @param receiver The receiver to register
     * @param path The path of the data the receiver should receive
     */
    public void registerReceiver(Receiver receiver, Path path) {
        receivers.getOrCreateTree(path).value = receiver;
    }
}
