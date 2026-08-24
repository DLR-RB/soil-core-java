package soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import soil.components.Provider;
import soil.data.Path;
import soil.data.SampleTree;
import soil.data.Tree;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A provider that can combine outputs from multiple providers.
 */
public class ProxyProvider implements Provider {

    private record NamedTree(@NotNull String name, @NotNull SampleTree tree) { }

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

    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {

        return tree(path, start, end, depth, limitPerNode, providers);
    }

    private CompletableFuture<SampleTree> tree(
            Path path,
            Instant start,
            Instant end,
            Long depth,
            Long limitPerNode,
            Tree<Provider> providers) {

        CompletableFuture<SampleTree> own;
        if (providers.value == null) {
            own = CompletableFuture.completedFuture(SampleTree.empty());
        } else {
            own = providers.value.tree(path, start, end, depth, limitPerNode);
        }

        if (!providers.hasChildren() || (depth != null && depth == 0)) {
            return own;
        }

        List<CompletableFuture<NamedTree>> nested = new ArrayList<>();

        Long childDepth = depth == null ? null : depth - 1;

        if (path.isEmpty()) {
            for (var e : providers.children.entrySet()) {
                nested.add(tree(Path.empty(), start, end, childDepth, limitPerNode, e.getValue())
                        .thenApply(t -> new NamedTree(e.getKey(), t))
                );
            }
            return own.thenCombine(allNamed(nested), this::replace);
        }

        String name = path.getFirst();
        Tree<Provider> child = providers.getChild(name);

        if (child == null) {
            return own.thenCombine(allNamed(nested), this::replace);
        }

        return tree(path.dropFirst(), start, end, childDepth, limitPerNode, child)
                .thenCombine(own, (childTree, ownTree) ->
                                replace(ownTree, name, childTree)
                );
    }

    private CompletableFuture<List<NamedTree>> allNamed(List<CompletableFuture<NamedTree>> futures) {
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .thenApply(v -> futures.stream().map(CompletableFuture::join).toList());
    }

    private SampleTree replace(SampleTree parent, List<NamedTree> children) {
        Map<String, SampleTree> result = new HashMap<>(parent.children());
        for (NamedTree child : children) {
            SampleTree childTree = child.tree();
            if (childTree.isEmpty()) {
                result.remove(child.name());
                continue;
            }
            result.put(child.name(), childTree);
        }
        return new SampleTree(parent.samples(), result);
    }

    private SampleTree replace(SampleTree parent, String name, SampleTree child) {
        Map<String, SampleTree> result = new HashMap<>(parent.children());
        if (child.isEmpty()) {
            result.remove(name);
        } else {
            result.put(name, child);
        }
        return new SampleTree(parent.samples(), result);
    }
}
