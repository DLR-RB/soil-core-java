package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.nodes.provider.typed.PathProviderNode;
import soil.primitives.Path;

public class DefaultPathProviderNode extends DefaultProviderNode implements PathProviderNode {

    public DefaultPathProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
