package de.dlr.soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Provider;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.provider.typed.PathProviderNode;

/**
 * A node that provides paths
 */
public class DefaultPathProviderNode extends DefaultProviderNode implements PathProviderNode {

    /**
     * Create a node that provides paths
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultPathProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
