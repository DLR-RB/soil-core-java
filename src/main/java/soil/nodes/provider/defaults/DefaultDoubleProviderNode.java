package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.data.Path;
import soil.nodes.provider.typed.DoubleProviderNode;

public class DefaultDoubleProviderNode extends DefaultProviderNode implements DoubleProviderNode {

    public DefaultDoubleProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
