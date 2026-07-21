package soil.nodes.provider.typed;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

import soil.nodes.provider.ProviderNode;

/**
 * A node that contains doubles
 */
public interface DoubleProviderNode extends ProviderNode {

    /**
     * Get the current double value, if it is a double.
     * <br>
     * If the current value is not a double, then `null` is returned,
     * even if a previous double value exists.
     * @return The current value
     */
    default CompletableFuture<@Nullable Double> get() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.doubleValue();
        });
    }
}
