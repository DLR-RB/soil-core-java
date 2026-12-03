package de.dlr.soil.log;

import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;

/**
 * A fake logger that ignores all log messages.
 * <br>
 * Use `NoLogger.get()` to access an instance.
 */
public class NoLogger implements Logger, Receiver {

    /** The already completed future that is returned on most code paths */
    private static final CompletableFuture<Void> COMPLETED = CompletableFuture.completedFuture(null);

    private final Path path = new Path();

    /**
     * Private constructor.
     * Use `NoLogger.get()` to access an instance.
     */
    private NoLogger() {

    }

    /**
     * A holder class that is not loader with NoLogger, so that the first call to NoLogger.get() creates the singleton object.
     * JVM class initialization guarantees that INSTANCE is created exactly once, even with multiple threads.
     */
    private static class Holder {
        private static final NoLogger INSTANCE = new NoLogger();
    }

    /**
     * Get a logger that does nothing.
     * <br>
     * The method returns the singleton instance of the logger.
     * @return An instance that discards all logs
     */
    public static NoLogger get() {
        return Holder.INSTANCE;
    }

    @Override
    public @NotNull Receiver receiver() {
        // The logger is also a fake receiver, to get and ignore log messages.
        return this;
    }

    @Override
    public Path path() {
        return path;
    }

    @Override
    public @NotNull CompletableFuture<Void> setLevel(@NotNull LogLevel level) {
        // Ignore the level
        return COMPLETED;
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
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        // Ignore all logs
        return COMPLETED;
    }

    /**
     * Log a trace message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> trace(@NotNull String message) {
        return COMPLETED;
    }

    /**
     * Log a debug message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> debug(@NotNull String message) {
        return COMPLETED;
    }

    /**
     * Log an info message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> info(@NotNull String message)  {
        return COMPLETED;
    }

    /**
     * Log a warning message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> warn(@NotNull String message)  {
        return COMPLETED;
    }

    /**
     * Log an error message
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> error(@NotNull String message) {
        return COMPLETED;
    }

    /**
     * Log a trace format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> trace(@NotNull String message, Object... args) {
        return COMPLETED;
    }

    /**
     * Log a debug format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> debug(@NotNull String message, Object... args) {
        return COMPLETED;
    }

    /**
     * Log an info format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> info(@NotNull String message, Object... args)  {
        return COMPLETED;
    }

    /**
     * Log a warning format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> warn(@NotNull String message, Object... args)  {
        return COMPLETED;
    }

    /**
     * Log an error format string
     * @param message The message to log
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> error(@NotNull String message, Object... args) {
        return COMPLETED;
    }

    @Override
    public @NotNull Logger child(@NotNull String component) {
        return this;
    }

    @Override
    public @NotNull Logger child(@NotNull String component, @NotNull LogLevel level) {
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
        return COMPLETED;
    }

}
