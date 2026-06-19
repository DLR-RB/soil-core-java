package soil.log;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Receiver;
import soil.primitives.Path;
import soil.primitives.SampleTree;

/**
 * A fake logger that ignores all log messages
 */
public class NoLogger implements Logger, Receiver {

    @Override
    public Receiver receiver() {
        // The logger is also a fake receiver, to get and ignore log messages.
        return this;
    }

    @Override
    public Path path() {
        return new Path();
    }

    @Override
    public CompletableFuture<Void> setLevel(@NotNull LogLevel level) {
        // Ignore the level
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Get the current log level threshold for this logger.
     *
     * @return The current log level
     */
    public @NotNull CompletableFuture<@Nullable LogLevel> getLevel() {
        return CompletableFuture.completedFuture(LogLevel.ERROR);
    }

    @Override
    public CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        // Ignore all logs
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log a trace message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> trace(@NotNull String message) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log a debug message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> debug(@NotNull String message) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log an info message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> info(@NotNull String message)  {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log a warning message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> warn(@NotNull String message)  {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log an error message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> error(@NotNull String message) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log a trace format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> trace(@NotNull String message, Object... args) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log a debug format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> debug(@NotNull String message, Object... args) {
        return log(LogLevel.DEBUG, message, args);
    }

    /**
     * Log an info format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> info(@NotNull String message, Object... args)  {
        return log(LogLevel.INFO, message, args);
    }

    /**
     * Log a warning format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> warn(@NotNull String message, Object... args)  {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Log an error format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public CompletableFuture<Void> error(@NotNull String message, Object... args) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull Logger child(@NotNull String component) {
        return this;
    }

    @Override
    public @NotNull Logger child(@NotNull String component, LogLevel level) {
        // Return self, we just ignore everything anyway
        return this;
    }

    // MARK: Receiver

    /**
     * Receive a tree and ignore it.
     */
    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        // Ignore all data
        return CompletableFuture.completedFuture(null);
    }

}
