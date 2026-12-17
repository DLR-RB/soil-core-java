package de.dlr.soil.log;

import java.util.Locale;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents the standard log levels with priority for filtering.
 */
public enum LogLevel {

    /** Very log priority messages for tracing */
    TRACE(0),

    /** Low priority messages for debugging */
    DEBUG(1),

    /** Informational messages about system status */
    INFO(2),

    /** Potentially problematic information */
    WARN(3),

    /** Failures of the program and state corruption */
    ERROR(4);

    private final int priority;

    /**
     * Create a log level from a priority
     * @param priority The priority that matches the level
     */
    LogLevel(int priority) {
        this.priority = priority;
    }

    /**
     * Get the priority.
     * @return numeric priority of the log level; higher means more severe
     */
    public int priority() {
        return priority;
    }

    @Override
    public @NotNull String toString() {
        return this == WARN ? "warning" : name().toLowerCase(Locale.ROOT);
    }

    /**
     * Create a log level from a raw string
     * @param raw The raw string of the level
     * The name "warn", which was used by version 1.6.0 and earlier, is also accepted.
     * @return The matching log level, or null
     */
    public static @Nullable LogLevel from(@NotNull String raw) {
        try {
            String name = raw.toUpperCase(Locale.ROOT);
            return name.equals("WARNING") ? WARN : LogLevel.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}