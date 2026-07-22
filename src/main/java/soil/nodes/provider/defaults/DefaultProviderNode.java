package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.ProviderNode;
import soil.nodes.tree.DefaultTreeNode;

/**
 * A node that has a provider
 */
public class DefaultProviderNode extends DefaultTreeNode implements ProviderNode {

    private final Provider provider;

    /**
     * Create a node that provides values
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(path);
        this.provider = provider;
    }

    @Override
    public @NotNull Provider provider() {
        return provider;
    }
}
