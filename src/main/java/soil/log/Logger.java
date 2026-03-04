package soil.log;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

import soil.nodes.receiver.typed.StringReceiverNode;

/**
 * A simple logger that uses a non-persistent log level
 * to work directly with receivers.
 */
public interface Logger extends StringReceiverNode {

    /**
     * Updates the log level threshold for this logger.
     *
     * @param level The new log level
     */
    public CompletableFuture<Void> setLevel(@NotNull LogLevel level);

    CompletableFuture<Void> trace(@NotNull String message);

    CompletableFuture<Void> debug(@NotNull String message);

    CompletableFuture<Void> info(@NotNull String message);

    CompletableFuture<Void> warn(@NotNull String message);

    CompletableFuture<Void> error(@NotNull String message);

    /**
     * Creates a child logger under this logger hierarchy.
     * The child inherits the parent's log level threshold.
     *
     * @param component The subcomponent name; never null
     * @return A new Logger instance representing the child
     */
    @NotNull Logger child(@NotNull String component);

    /**
     * Creates a child logger under this logger hierarchy.
     * The child inherits the parent's log level threshold.
     *
     * @param component The subcomponent name; never null
     * @param level The log level to set for the child
     * @return A new Logger instance representing the child
     */
    @NotNull Logger child(@NotNull String component, LogLevel level);
}
