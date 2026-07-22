package soil.log;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import soil.components.Receiver;
import soil.data.Path;

import java.util.concurrent.CompletableFuture;

/**
 * A convenience wrapper to better work with nullable loggers
 */
public class OptionalLogger implements Logger {

    /** The already completed future that is returned on most code paths */
    private static final CompletableFuture<Void> COMPLETED = CompletableFuture.completedFuture(null);

    private @Nullable Logger logger;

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
        if (logger == null) {
            return COMPLETED;
        }
        return logger.setLevel(level);
    }

    @Override
    public @NotNull CompletableFuture<@Nullable LogLevel> getLevel() {
        if (logger == null) {
            return CompletableFuture.completedFuture(LogLevel.WARN);
        }
        return logger.getLevel();
    }

    @Override
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        if (logger == null) {
            return COMPLETED;
        }
        return logger.log(msgLevel, message);
    }

    @Override
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel level, @NotNull String format, Object... args) {
        if (logger == null) {
            return COMPLETED;
        }
        // The default implementation is not efficient,
        // because the format string is constructed even if the message is ignored
        return logger.log(level, format, args);
    }

    @Override
    public @NotNull Receiver receiver() {
        if (logger == null) {
            throw new RuntimeException("OptionalLogger.receiver() is unavailable");
        }
        return logger.receiver();
    }

    @Override
    public @NotNull Logger child(@NotNull String component) {
        if (logger == null) {
            throw new RuntimeException("OptionalLogger.child() is unavailable");
        }
        return logger.child(component);
    }

    @Override
    public @NotNull Logger child(@NotNull String component, @NotNull LogLevel level) {
        if (logger == null) {
            throw new RuntimeException("OptionalLogger.child() is unavailable");
        }
        return logger.child(component, level);
    }

    @Override
    public Path path() {
        if (logger == null) {
            throw new RuntimeException("OptionalLogger.path() is unavailable");
        }
        return logger.path();
    }
}
