package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.DataProviderNode;

public class DefaultDataProviderNode extends DefaultProviderNode implements DataProviderNode {

    public DefaultDataProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
