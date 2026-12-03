package de.dlr.soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.components.Provider;
import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.provider.typed.DoubleProviderNode;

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
