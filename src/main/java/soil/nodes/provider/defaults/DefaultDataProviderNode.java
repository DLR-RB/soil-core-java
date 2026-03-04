package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.nodes.provider.typed.DataProviderNode;
import soil.primitives.Path;

public class DefaultDataProviderNode extends DefaultProviderNode implements DataProviderNode {

    public DefaultDataProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
