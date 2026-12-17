package de.dlr.soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Tree;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A proxy that can combine multiple storage components at different paths into a single storage.
 */
public class ProxyStorage implements Storage {

    private final ProxyReceiver receiver;

    private final ProxyProvider provider;

    private final Tree<Storage> deletion;

    /**
     * Create a new proxy storage.
     */
    public ProxyStorage() {
        this.receiver = new ProxyReceiver();
        this.provider = new ProxyProvider();
        this.deletion = new Tree<>();
    }

    /**
     * Register a new storage for a path.
     * <br>
     * The storage will be queried for data at this path, and receive data for this path.
     * If other providers are registered for more specific paths, then this data is used instead.
     * @param storage The storage to register
     * @param path The path of the data the storage should be used for
     */
    public void registerStorage(Storage storage, Path path) {
        provider.registerProvider(storage, path);
        receiver.registerReceiver(storage, path);
        deletion.getOrCreateTree(path).value = storage;
    }

    // MARK: Provider

    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {
        return provider.tree(path, start, end, depth, limitPerNode);
    }

    // MARK: Receiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return receiver.accept(tree, path);
    }

    // MARK: Storage

    @Override
    public @NotNull CompletableFuture<Void> delete(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {
        return delete(path, start, end, depth, limitPerNode, deletion);
    }

    private CompletableFuture<Void> delete(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode,
            @NotNull Tree<Storage> handlers) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        if (handlers.value != null) {
            futures.add(handlers.value.delete(path, start, end, depth, limitPerNode));
        }

        // Follow the requested path to find matching storages.
        // The depth is relative to the end of the path, so it isn't reduced here
        if (!path.isEmpty()) {
            Tree<Storage> child = handlers.getChild(path.getFirst());
            if (child != null) {
                futures.add(delete(path.dropFirst(), start, end, depth, limitPerNode, child));
            }
        } else if (depth == null || depth > 0) {
            // Below the path, each level reduces the depth by one.
            // This means that a storage at a.b.c will be matched if "a" is deleted with depth 2
            Long childDepth = depth == null ? null : depth - 1;
            for (Tree<Storage> child : handlers.children.values()) {
                futures.add(delete(Path.empty(), start, end, childDepth, limitPerNode, child));
            }
        }

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }
}
