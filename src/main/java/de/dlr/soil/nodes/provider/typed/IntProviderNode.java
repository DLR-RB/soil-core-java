package de.dlr.soil.nodes.provider.typed;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.nodes.provider.ProviderNode;

/**
 * A node that contains integers
 */
public interface IntProviderNode extends ProviderNode {

    /**
     * Get the current integer value, if it is an integer
     * <br>
     * If the current value is not an integer, then `null` is returned,
     * even if a previous integer value exists.
     * @return The current value
     */
    default @NotNull CompletableFuture<@Nullable Long> get() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.integerValue();
        });
    }
}
