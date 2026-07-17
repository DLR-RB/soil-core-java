package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.PathProviderNode;

public class DefaultPathProviderNode extends DefaultProviderNode implements PathProviderNode {

    public DefaultPathProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
