package de.dlr.soil.log;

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
        return name().toLowerCase();
    }

    /**
     * Create a log level from a raw string
     * @param raw The raw string of the level
     * @return The matching log level, or null
     */
    public static @Nullable LogLevel from(@NotNull String raw) {
        try {
            return LogLevel.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}