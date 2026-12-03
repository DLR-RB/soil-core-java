package de.dlr.soil.log;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.receiver.defaults.DefaultStringReceiverNode;

/**
 * A simple logger that uses a non-persistent log level
 * to work directly with receivers.
 */
public class DefaultLogger extends DefaultStringReceiverNode implements Logger {

    /// The log level of this logger
    private volatile @NotNull LogLevel level;

    /**
     * Constructor for root or child loggers.
     *
     * @param path The path of the logging node in the tree
     * @param receiver The backend consumer; never null
     * @param level The initial log level threshold for this node
     */
    public DefaultLogger(@NotNull Path path, @NotNull Receiver receiver, @NotNull LogLevel level) {
        super(receiver, path);
        this.level = level;
    }

    /**
     * Constructor for the root logger.
     *
     * @param receiver The backend consumer; never null
     * @param level The initial log level threshold for this node
     */
    public DefaultLogger(@NotNull Receiver receiver, @NotNull LogLevel level) {
        super(receiver, new Path());
        this.level = level;
    }

    /**
     * Updates the log level threshold for this logger.
     *
     * @param level The new log level
     * @return A future to wait for completion
     */
    @Override
    public @NotNull CompletableFuture<Void> setLevel(@NotNull LogLevel level) {
        this.level = level;
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Returns the current log level threshold.
     *
     * @return The current log level
     */
    @Override
    public @NotNull CompletableFuture<@Nullable LogLevel> getLevel() {
        return CompletableFuture.completedFuture(level);
    }

    /**
     * Check if a log level is disabled
     * @param level The level to check
     * @return `true`, if messages with the given log level are ignored
     */
    public boolean isDisabled(@NotNull LogLevel level) {
        return level.priority() < this.level.priority();
    }

    /**
     * Log a message at the given level.
     * Messages below the logger's level are ignored.
     *
     * @param msgLevel The log level of the message
     * @param message  The log message
     */
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        if (isDisabled(msgLevel)) {
            // Early exit for messages below the threshold
            return CompletableFuture.completedFuture(null);
        }
        return logUnconditionally(msgLevel, message);
    }

    /**
     * Log a formatted string at the given level.
     * Messages below the logger's level are ignored.
     *
     * @param msgLevel The log level of the message; never null
     * @param format  The log message; never null
     * @param args The arguments for the format string
     */
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String format, Object... args) {
        // Note: We override the default implementation,
        // because we don't want to create the format string
        // if the message is ignored

        if (isDisabled(msgLevel)) {
            // Early exit for messages below the threshold
            return CompletableFuture.completedFuture(null);
        }
        return logUnconditionally(msgLevel, String.format(format, args));
    }

    // MARK: Internal functions

    private CompletableFuture<Void> logUnconditionally(@NotNull LogLevel msgLevel, @NotNull String message) {
        // Send message to backend receiver
        Value value = Value.of(message);
        // Using acceptCurrent() ensures that a timestamp is added
        return receiver().acceptCurrent(value, path().appending(msgLevel.toString()));
    }

    // MARK: Child loggers

    /**
     * Creates a child logger under this logger hierarchy.
     * The child inherits the parent's log level threshold.
     *
     * @param component The subcomponent name; never null
     * @return A new Logger instance representing the child
     */
    public @NotNull Logger child(@NotNull String component) {
        return new DefaultLogger(path().appending(component), receiver(), level);
    }

    /**
     * Creates a child logger under this logger hierarchy.
     * The child inherits the parent's log level threshold.
     *
     * @param component The subcomponent name; never null
     * @param level The log level to set for the child
     * @return A new Logger instance representing the child
     */
    public @NotNull Logger child(@NotNull String component, @NotNull LogLevel level) {
        return new DefaultLogger(path().appending(component), receiver(), level);
    }
}
