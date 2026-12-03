package de.dlr.soil.nodes.provider.typed;

import org.jetbrains.annotations.NotNull;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.data.Path;
import de.dlr.soil.nodes.provider.ProviderNode;

/**
 * A node that contains paths
 */
public interface PathProviderNode extends ProviderNode {

    /**
     * Get the current path value, if it is a path.
     * <br>
     * If the current value is not a path, then `null` is returned,
     * even if a previous path value exists.
     * @return The current value
     */
    default @NotNull CompletableFuture<@Nullable Path> get() {
        return currentValue().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return value.pathValue();
        });
    }
}
