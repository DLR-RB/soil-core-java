package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.StringProviderNode;

/**
 * A node that provides strings
 */
public class DefaultStringProviderNode extends DefaultProviderNode implements StringProviderNode {

    /**
     * Create a node that provides strings
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultStringProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
