package de.dlr.soil.nodes.provider.typed;

import org.jetbrains.annotations.NotNull;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.nodes.provider.ProviderNode;

/**
 * A node that contains strings
 */
public interface StringProviderNode extends ProviderNode {

    /**
     * Get the current string value, if it is a string.
     * <br>
     * If the current value is not a string, then `null` is returned,
     * even if a previous string value exists.
     * @return The current value
     */
    default @NotNull CompletableFuture<@Nullable String> get() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.stringValue();
        });
    }
}
