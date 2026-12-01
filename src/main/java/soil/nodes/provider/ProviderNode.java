package soil.nodes.provider;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Provider;
import soil.data.Sample;
import soil.data.SampleTree;
import soil.data.Value;
import soil.nodes.provider.defaults.DefaultProviderNode;
import soil.nodes.provider.defaults.DefaultDataProviderNode;
import soil.nodes.provider.defaults.DefaultDoubleProviderNode;
import soil.nodes.provider.defaults.DefaultIntProviderNode;
import soil.nodes.provider.defaults.DefaultPathProviderNode;
import soil.nodes.provider.defaults.DefaultStringProviderNode;
import soil.nodes.provider.typed.DataProviderNode;
import soil.nodes.provider.typed.DoubleProviderNode;
import soil.nodes.provider.typed.IntProviderNode;
import soil.nodes.provider.typed.PathProviderNode;
import soil.nodes.provider.typed.StringProviderNode;
import soil.nodes.tree.TreeNode;

/**
 * A node in the tree of a provider.
 */
public interface ProviderNode extends TreeNode {

    /**
     * Get the provider attached to this node
     * @return The provider of the node data
     * */
    @NotNull Provider provider();

    // MARK: Get

    /**
     * Check if the current value at this node is null
     * @return A future returning true, if the value is null
     */
    default @NotNull CompletableFuture<@Nullable Boolean> isNull() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.isNull();
        });
    }

    /**
     * Get the current value
     * @return A future that returns the current value
     * */
    default @NotNull CompletableFuture<@Nullable Value>currentValue() {
        return currentSample().thenApply(sample -> {
            if (sample == null) {
                return null;
            }
            return sample.value();
        });
    }

    /**
     * Provide the current sample
     * @return A future providing the most recent sample at this node
     */
    default @NotNull CompletableFuture<@Nullable Sample> currentSample() {
        return provider().currentSample(path());
    }

    /**
     * Get the value for the node at a specific point in time.
     * <br>
     * The closest sample older than or equal to the provided timestamp is returned.
     * @param beforeOrAt The instant for which to get the value of the node.
     * @return A future providing the sample containing the value of the node at the given time.
     */
    default @NotNull CompletableFuture<@Nullable Sample> sample(@Nullable Instant beforeOrAt) {
        return provider().sample(path(), beforeOrAt);
    }

    /**
     * Get the current values of a path, including sub-paths.
     * @param depth The maximum depth of the subtree to include
     * @return The specified subtree at the current point in time.
     */
    default @NotNull CompletableFuture<@NotNull SampleTree> currentTree(@Nullable Long depth) {
        return provider().tree(path(), null, Instant.now(), depth, 1L);
    }

    /**
     * Get the current values of a path, including all sub-paths.
     * @return The full subtree at the current point in time.
     */
    default @NotNull CompletableFuture<SampleTree> currentTree() {
        return currentTree(null);
    }

    /**
     * Create a generic node for a child of this node.
     * @param name The name of the child.
     * @return The node representing the child.
     */
    default @NotNull ProviderNode child(@NotNull String name) {
        return new DefaultProviderNode(provider(), path().appending(name));
    }

    // MARK: Children

    /**
     * Create a typed node for a child of this node that provides integers.
     * @param name The name of the child
     * @return The integer node
     */
    default @NotNull IntProviderNode intChild(@NotNull String name) {
        return new DefaultIntProviderNode(provider(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that provides doubles.
     * @param name The name of the child
     * @return The double node
     */
    default @NotNull DoubleProviderNode doubleChild(@NotNull String name) {
        return new DefaultDoubleProviderNode(provider(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that provides strings.
     * @param name The name of the child
     * @return The string node
     */
    default @NotNull StringProviderNode stringChild(@NotNull String name) {
        return new DefaultStringProviderNode(provider(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that provides data.
     * @param name The name of the child
     * @return The data node
     */
    default @NotNull DataProviderNode dataChild(@NotNull String name) {
        return new DefaultDataProviderNode(provider(), path().appending(name));
    }

    /**
     * Create a typed node for a child of this node that provides paths.
     * @param name The name of the child
     * @return The path node
     */
    default @NotNull PathProviderNode pathChild(@NotNull String name) {
        return new DefaultPathProviderNode(provider(), path().appending(name));
    }
}
