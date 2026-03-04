package soil.nodes.provider.defaults;

import org.jetbrains.annotations.NotNull;

import soil.components.Provider;
import soil.nodes.provider.typed.DoubleProviderNode;
import soil.primitives.Path;

public class DefaultDoubleProviderNode extends DefaultProviderNode implements DoubleProviderNode {

    public DefaultDoubleProviderNode(@NotNull Provider provider, @NotNull Path path) {
        super(provider, path);
    }
}
