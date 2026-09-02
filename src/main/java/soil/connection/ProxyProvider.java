package soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import soil.components.Provider;
import soil.data.BaseTree;
import soil.data.Path;
import soil.data.SampleTree;
import soil.data.Tree;

import java.time.Instant;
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
     * The proxy will select the deepest provider found for the path,
     * and then query this provider for the tree.
     * It will also query all deeper providers as needed according to the provided depth.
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
        // First we need to find the deepest node along the path that has a provider,
        // which will be the one that is queried. All higher providers are ignored and not queries,
        // since all of their data would be overwritten by the deeper provider anyway.
        List<Tree<Provider>> nodes = providers.existingNodesAlongPath(path);
        @NotNull Tree<Provider> provider = providers;
        int indexOfDeepestProvider = 0; // The index of the provider, and the number of path components to drop
        for (int index = nodes.size() - 1; index >= 0; index -= 1) {
            if (nodes.get(index).value != null) {
                provider = nodes.get(index);
                indexOfDeepestProvider = index;
                break;
            }
        }
        @NotNull Path remainingPath = path.dropFirst(indexOfDeepestProvider);
        // Here we know that there are no providers along the remaining path,
        // but there may still be providers below the remaining path.
        // We have to query those as well, depending on the depth, since they may overwrite
        // data from the provider we just found.

        // We compute the tree at the found provider, since it's the base for additional modifications
        // with data from nested providers
        CompletableFuture<SampleTree> rootTree = treeOfProviderNode(remainingPath, start, end, depth, limitPerNode, provider);

        // Move to the tree node corresponding the path.
        // We will replace parts of the data from there original tree with
        // data from deeper providers, if there are any
        if (!remainingPath.isEmpty()) {
            Tree<Provider> nodeAtPath = provider.existingTree(remainingPath);
            if (nodeAtPath == null) {
                // There are no providers deeper than the provider we found earlier,
                // so we can just return that data
                return rootTree;
            }
            provider = nodeAtPath;
        }
        // At this point, we have the root tree as the base of the result
        // We now need to recursively traverse into the tree,
        // and replace any trees we can find from other providers
        // A provider at a node will replace all data at that node in the original tree

        // We know that there may be other providers deeper in the tree,
        // but we don't know if they are actually used, because that depends on the depth
        // We want to avoid unnecessarily copying the tree, if we can
        if (!hasProviderBelow(provider, depth)) {
            // There are no applicable providers deeper than the provider, so we can just return that data
            return rootTree;
        }
        final Tree<Provider> providerAtPath = provider;
        // Since other providers will be called, we have to copy the tree (it may be immutable)
        // Then we pass the mutable tree to the function to have some of its data replaced
        return rootTree.thenApply(BaseTree::copy).thenCompose(root ->
                treeWithReplacementsByDeeperProviders(root, start, end, depth, limitPerNode, providerAtPath)
        );
    }

    private @NotNull CompletableFuture<@NotNull SampleTree> treeWithReplacementsByDeeperProviders(
            @NotNull SampleTree root,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode,
            @NotNull Tree<Provider> node) {
        if (!hasProviderBelow(node, depth)) {
            // There are no applicable providers deeper than the provider, so we can just return that data
            return CompletableFuture.completedFuture(root);
        }
        // Override the tree if there is a provider
        CompletableFuture<SampleTree> result = CompletableFuture.completedFuture(root);

        // For each child provider, we get the tree, convert it to a (name, tree) tuple,
        // and then replace that part in the tree returned by the root
        Long childDepth = depth == null ? null : depth - 1;
        for (var e : node.children.entrySet()) {
            result = result.thenCompose(tree -> {
                @Nullable CompletableFuture<SampleTree> child = childTree(start, end, childDepth, limitPerNode, e.getValue());
                if (child == null) {
                    return CompletableFuture.completedFuture(tree);
                }
                return child.thenApply(childTree -> {
                    System.out.println("Replacing tree for child " + e.getKey() + ": " + childTree);
                    tree.replace(e.getKey(), childTree);
                    return tree;
                });
            });
        }
        return result;
    }

    private @Nullable CompletableFuture<@NotNull SampleTree> childTree(
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode,
            @NotNull Tree<Provider> node) {
        // Override the tree if there is a provider
        @Nullable CompletableFuture<SampleTree> result = null;
        if (node.value != null) {
            result = node.value.tree(Path.empty(), start, end, depth, limitPerNode);
        }
        final Long childDepth;
        if (depth != null) {
            if (depth <= 0) {
                return result;
            }
            childDepth = depth - 1;
        } else {
            childDepth = null;
        }
        if (result == null) {
            result = CompletableFuture.completedFuture(new SampleTree());
        }

        // For each child provider, we get the tree, convert it to a (name, tree) tuple,
        // and then replace that part in the tree returned by the root
        for (var e : node.children.entrySet()) {
            result = result.thenCompose(tree -> {
                @Nullable CompletableFuture<SampleTree> child = childTree(start, end, childDepth, limitPerNode, e.getValue());
                if (child == null) {
                    return CompletableFuture.completedFuture(tree);
                }
                return child.thenApply(childTree -> {
                    System.out.println("Replacing tree for child " + e.getKey() + ": " + childTree);
                    tree.replace(e.getKey(), childTree);
                    return tree;
                });
            });
        }
        return result;
    }

    private boolean hasProviderBelow(Tree<Provider> node, @Nullable Long depth) {
        if (!node.hasChildren()) {
            return false;
        }
        Long childDepth = depth == null ? null : depth - 1;
        for (Tree<Provider> child: node.children.values()) {
            if (child.value != null) {
                return true;
            }
            if (hasProviderBelow(child, childDepth)) {
                return true;
            }
        }
        return false;
    }

    private @NotNull CompletableFuture<@NotNull SampleTree> treeOfProviderNode(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode,
            @NotNull Tree<Provider> provider) {
        if (provider.value == null) {
            return CompletableFuture.completedFuture(SampleTree.empty());
        }
        return provider.value.tree(path, start, end, depth, limitPerNode);
    }
}
