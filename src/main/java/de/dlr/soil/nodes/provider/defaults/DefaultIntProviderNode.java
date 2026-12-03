package de.dlr.soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Provider;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.provider.typed.IntProviderNode;

/**
 * A node that provides integers
 */
public class DefaultIntProviderNode extends DefaultProviderNode implements IntProviderNode {

    /**
     * Create a node that provides integers
     * @param provider The provider of the values
     * @param path The path of the node in the tree
     */
    public DefaultIntProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
