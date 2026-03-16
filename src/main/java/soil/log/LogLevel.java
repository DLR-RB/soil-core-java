package soil.log;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents the standard log levels with priority for filtering.
 */
public enum LogLevel {
    TRACE(0),
    DEBUG(1),
    INFO(2),
    WARN(3),
    ERROR(4);

    private final int priority;

    LogLevel(int priority) {
        this.priority = priority;
    }

    /**
     * @return numeric priority of the log level; higher means more severe
     */
    public int priority() {
        return priority;
    }

    @Override
    public @NotNull String toString() {
        return name().toLowerCase();
    }

    public static @Nullable LogLevel from(@NotNull String s) {
        try {
            return LogLevel.valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}