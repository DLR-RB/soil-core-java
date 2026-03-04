package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.nodes.provider.typed.StringProviderNode;
import soil.primitives.Path;

public class DefaultStringProviderNode extends DefaultProviderNode implements StringProviderNode {

    public DefaultStringProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
