package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.primitives.Path;
import soil.components.Provider;
import soil.nodes.provider.ProviderNode;
import soil.nodes.tree.DefaultTreeNode;

public class DefaultProviderNode extends DefaultTreeNode implements ProviderNode {

    private final Provider provider;

    public DefaultProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(path);
        this.provider = provider;
    }

    @Override
    public Provider provider() {
        return provider;
    }
}
