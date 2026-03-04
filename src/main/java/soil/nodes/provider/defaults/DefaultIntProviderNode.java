package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.nodes.provider.typed.IntProviderNode;
import soil.primitives.Path;

public class DefaultIntProviderNode extends DefaultProviderNode implements IntProviderNode {

    public DefaultIntProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
