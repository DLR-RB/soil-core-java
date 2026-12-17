package de.dlr.soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Provider;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.SubTree;
import de.dlr.soil.data.Tree;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A provider that can combine outputs from multiple providers.
 * <br>
 * The proxy provides data according to the following rules:
 * - A registered provider is responsible for provider data at and below the path it is registered for
 * - Deeper providers overwrite data from higher providers, even if they provide no data,
 *   e.g. a provider for Path("a","b") will overwrite data of a provider at Path("a").
 *   The remaining data of "a" will remain untouched
 */
public class ProxyProvider implements Provider {

    /** A tree storing the providers for their assigned paths */
    private final Tree<Provider> providers;

    /**
     * Create a new proxy provider.
     */
    public ProxyProvider() {
        providers = new Tree<>();
    }

    /**
     * Register a new provider for a path.
     * <br>
     * The provider will be queried for data at this path.
     * If other providers are registered for more specific paths, then this data is used instead.
     * @param provider The provider to register
     * @param path The path of the data the provider should be used for
     */
    public void registerProvider(Provider provider, Path path) {
        providers.getOrCreateTree(path).value = provider;
    }

    /**
     * Query the tree for a path.
     * <br>
     * The deepest provider at or above the path provides the base of the result.
     * Each provider registered below the path (within the depth) then replaces the data of the base
     * at and below the path where it is registered. All other data of the base is kept.
     * @param path The requested path
     * @param start The start of the interval (exclusive). Defaults to beginning of time
     * @param end The end of the interval (inclusive). Defaults to end of time
     * @param depth The number of levels to include below the path
     * @param limitPerNode The maximum number of samples for each node in the tree
     * @return The requested tree
     */
    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {
        CompletableFuture<SampleTree> base = baseTree(path, start, end, depth, limitPerNode);

        Tree<Provider> node = providers.existingTree(path);
        if (node == null) {
            return base;
        }
        List<SubTree<Provider>> mounted = new ArrayList<>();
        collectProvidersBelow(node, Path.empty(), depth, mounted);
        if (mounted.isEmpty()) {
            return base;
        }

        // The base is copied, since the provider may return a tree that it still uses
        CompletableFuture<SampleTree> result = base.thenApply(SampleTree::copy);
        // Providers are ordered from higher to deeper paths, so that deeper providers take precedence
        for (SubTree<Provider> provider : mounted) {
            Long remaining = depth == null ? null : depth - provider.path().size();
            CompletableFuture<SampleTree> data = provider.tree()
                    .tree(Path.empty(), start, end, remaining, limitPerNode);
            // Nodes without samples are only of interest if no samples are requested
            boolean keepEmptyNodes = limitPerNode != null && limitPerNode <= 0;
            result = result.thenCombine(data, (tree, subtree) -> {
                if (keepEmptyNodes || !subtree.isEmpty()) {
                    insert(tree, provider.path(), subtree.copy());
                } else {
                    remove(tree, provider.path());
                }
                return tree;
            });
        }
        return result;
    }

    /**
     * Get the data from the deepest provider at or above the path.
     * Higher providers are not queried, since all of their data at the path is replaced.
     */
    private @NotNull CompletableFuture<SampleTree> baseTree(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {
        List<Tree<Provider>> nodes = providers.existingNodesAlongPath(path);
        for (int index = nodes.size() - 1; index >= 0; index -= 1) {
            Provider provider = nodes.get(index).value;
            if (provider != null) {
                return provider.tree(path.dropFirst(index), start, end, depth, limitPerNode);
            }
        }
        return CompletableFuture.completedFuture(SampleTree.empty());
    }

    /**
     * Collect the providers below a node, with their paths relative to the start node.
     * Higher providers are added before the providers below them.
     */
    private static void collectProvidersBelow(
            @NotNull Tree<Provider> node,
            @NotNull Path path,
            @Nullable Long depth,
            @NotNull List<SubTree<Provider>> result) {
        if (depth != null && path.size() >= depth) {
            return;
        }
        node.children.forEach((name, child) -> {
            Path childPath = path.appending(name);
            if (child.value != null) {
                result.add(new SubTree<>(childPath, child.value));
            }
            collectProvidersBelow(child, childPath, depth, result);
        });
    }

    /** Replace the node at a (non-empty) path, and create the nodes leading to it if needed */
    private static void insert(@NotNull SampleTree tree, @NotNull Path path, @NotNull SampleTree subtree) {
        tree.getOrCreateTree(path.dropLast()).children.put(path.getLast(), subtree);
    }

    /** Remove the node at a (non-empty) path, if it exists */
    private static void remove(@NotNull SampleTree tree, @NotNull Path path) {
        SampleTree parent = tree.existingTree(path.dropLast());
        if (parent != null) {
            parent.children.remove(path.getLast());
        }
    }
}
