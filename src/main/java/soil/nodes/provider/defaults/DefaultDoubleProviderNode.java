package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.DoubleProviderNode;

/**
 * A node that provides doubles
 */
public class DefaultDoubleProviderNode extends DefaultProviderNode implements DoubleProviderNode {

    /**
     * Create a node that provides doubles
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultDoubleProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
