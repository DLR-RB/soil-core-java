package de.dlr.soil.log;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.nodes.receiver.typed.StringReceiverNode;

/**
 * A simple logger that uses a non-persistent log level
 * to work directly with receivers.
 */
public interface Logger extends StringReceiverNode {

    /**
     * Updates the log level threshold for this logger.
     *
     * @param level The new log level
     * @return A future to wait for completion
     */
    @NotNull CompletableFuture<Void> setLevel(@NotNull LogLevel level);

    /**
     * Get the current log level threshold for this logger.
     *
     * @return A future that completes with the current log level
     */
    @NotNull CompletableFuture<@Nullable LogLevel> getLevel();

    /**
     * Log a message at the given level.
     * Messages below the logger's level are ignored.
     *
     * @param msgLevel The log level of the message; never null
     * @param message  The log message; never null
     * @return A future to wait for completion
     */
    @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message);

    /**
     * Log a formatted string at the given level.
     * Messages below the logger's level are ignored.
     *
     * @param level The log level of the message; never null
     * @param format  The log message; never null
     * @param args The arguments for the format string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> log(@NotNull LogLevel level, @NotNull String format, Object... args) {
        // The default implementation is not efficient,
        // because the format string is constructed even if the message is ignored
        return log(level, String.format(format, args));
    }

    /**
     * Log a trace message
     * @param message The message to log
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> trace(@NotNull String message) {
        return log(LogLevel.TRACE, message);
    }

    /**
     * Log a debug message
     * @param message The message to log
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> debug(@NotNull String message) {
        return log(LogLevel.DEBUG, message);
    }

    /**
     * Log an info message
     * @param message The message to log
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> info(@NotNull String message)  {
        return log(LogLevel.INFO, message);
    }

    /**
     * Log a warning message
     * @param message The message to log
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> warn(@NotNull String message)  {
        return log(LogLevel.WARN, message);
    }

    /**
     * Log an error message
     * @param message The message to log
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> error(@NotNull String message) {
        return log(LogLevel.ERROR, message);
    }

    /**
     * Log a trace format string
     * @param message The message to log
     * @param args Format arguments for the message string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> trace(@NotNull String message, Object... args) {
        return log(LogLevel.TRACE, message, args);
    }

    /**
     * Log a debug format string
     * @param message The message to log
     * @param args Format arguments for the message string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> debug(@NotNull String message, Object... args) {
        return log(LogLevel.DEBUG, message, args);
    }

    /**
     * Log an info format string
     * @param message The message to log
     * @param args Format arguments for the message string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> info(@NotNull String message, Object... args)  {
        return log(LogLevel.INFO, message, args);
    }

    /**
     * Log a warning format string
     * @param message The message to log
     * @param args Format arguments for the message string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> warn(@NotNull String message, Object... args)  {
        return log(LogLevel.WARN, message, args);
    }

    /**
     * Log an error format string
     * @param message The message to log
     * @param args Format arguments for the message string
     * @return A future to wait for completion
     */
    default @NotNull CompletableFuture<Void> error(@NotNull String message, Object... args) {
        return log(LogLevel.ERROR, message, args);
    }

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
    @NotNull Logger child(@NotNull String component, @NotNull LogLevel level);
}
