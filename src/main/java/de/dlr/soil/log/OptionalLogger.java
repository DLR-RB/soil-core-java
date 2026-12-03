package de.dlr.soil.log;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;

import java.util.concurrent.CompletableFuture;

/**
 * A convenience wrapper to better work with nullable loggers
 */
public class OptionalLogger implements Logger {

    /** The wrapped logger, if any */
    private volatile @Nullable Logger logger;

    /**
     * Create an empty logger
     */
    public OptionalLogger() {
        this(null);
    }

    /**
     * Wrap a logger
     * @param logger The logger to wrap
     */
    public OptionalLogger(@Nullable Logger logger) {
        this.logger = logger;
    }

    /**
     * Set the wrapped logger
     * @param logger The logger to wrap
     */
    public void setLogger(@Nullable Logger logger) {
        this.logger = logger;
    }

    /**
     * Get the currently wrapped logger
     * @return The current logger
     */
    public @Nullable Logger getLogger() {
        return logger;
    }

    @Override
    public @NotNull CompletableFuture<Void> setLevel(@NotNull LogLevel level) {
        return current().setLevel(level);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable LogLevel> getLevel() {
        return current().getLevel();
    }

    @Override
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        return current().log(msgLevel, message);
    }

    @Override
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel level, @NotNull String format, Object... args) {
        // The default implementation is not efficient,
        // because the format string is constructed even if the message is ignored
        return current().log(level, format, args);
    }

    @Override
    public @NotNull Receiver receiver() {
        return current().receiver();
    }

    @Override
    public @NotNull Logger child(@NotNull String component) {
        return current().child(component);
    }

    @Override
    public @NotNull Logger child(@NotNull String component, @NotNull LogLevel level) {
        return current().child(component, level);
    }

    @Override
    public Path path() {
        return current().path();
    }

    /**
     * The wrapped logger, or a logger that ignores all messages
     */
    private @NotNull Logger current() {
        Logger l = logger;
        return l != null ? l : NoLogger.get();
    }
}
