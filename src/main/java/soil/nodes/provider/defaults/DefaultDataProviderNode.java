package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.DataProviderNode;

/**
 * A node that provides data
 */
public class DefaultDataProviderNode extends DefaultProviderNode implements DataProviderNode {

    /**
     * Create a node that provides data
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultDataProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
