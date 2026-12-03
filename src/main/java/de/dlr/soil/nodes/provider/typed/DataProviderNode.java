package de.dlr.soil.nodes.provider.typed;

import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;
import java.util.concurrent.CompletableFuture;

import de.dlr.soil.nodes.provider.ProviderNode;

/**
 * A node that contains data
 */
public interface DataProviderNode extends ProviderNode {

    /**
     * Get the current data value, if it is data.
     * <br>
     * If the current value is not data, then `null` is returned,
     * even if a previous data value exists.
     * @return The current value
     */
    default @NotNull CompletableFuture<byte @Nullable []> get() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.dataValue();
        });
    }
}
