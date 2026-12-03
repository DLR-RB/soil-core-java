package de.dlr.soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Provider;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.provider.typed.DataProviderNode;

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
