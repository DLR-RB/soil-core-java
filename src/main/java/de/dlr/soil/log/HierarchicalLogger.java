package de.dlr.soil.log;

import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.storage.StorageNode;
import de.dlr.soil.nodes.storage.defaults.DefaultStringStorageNode;
import de.dlr.soil.nodes.storage.typed.StringStorageNode;


/**
 * A hierarchical logger class that uses the log level from the data model,
 * or from parent loggers.
 * <br>
 * For logging to a pure receiver with fixed log levels, see `Logger`.
 */
public class HierarchicalLogger extends DefaultStringStorageNode implements Logger {

    /**
     * The default log level used when no log level exists for any node in the path.
     */
    public static final LogLevel defaultLevel = LogLevel.WARN;

    /** The name of the child node storing the log level */
    private static final String LEVEL = "level";

    /** The logger of the parent node (null for the root node) */
    private final @Nullable HierarchicalLogger parent;

    private final StringStorageNode levelNode;

    /**
     * Constructor for root or child loggers.
     *
     * @param parent The parent logger
     * @param path The path of the logging node in the tree
     * @param storage The backing storage
     */
    public HierarchicalLogger(@NotNull HierarchicalLogger parent, @NotNull Path path, @NotNull Storage storage) {
        super(storage, path);
        this.parent = parent;
        levelNode = ((StorageNode) this).stringChild(LEVEL);
    }

    /**
     * Constructor for the root logger.
     * @param storage The backing storage
     */
    public HierarchicalLogger(@NotNull Storage storage) {
        super(storage, new Path());
        this.parent = null;
        levelNode = ((StorageNode) this).stringChild(LEVEL);
    }

    /**
     * Updates the log level threshold for this logger.
     *
     * @param level The new log level
     */
    public @NotNull CompletableFuture<Void> setLevel(@Nullable LogLevel level) {
        if (level == null) {
            // Without a level, the logger uses the level of its parent (or the default level at the root)
            return levelNode.setNull();
        }
        return levelNode.set(level.toString());
    }

    /**
     * Returns the current log level threshold for this node
     *
     * @return Current log level
     */
    public @NotNull CompletableFuture<@Nullable LogLevel> getLevel() {
        return levelNode.get().thenApply(value -> {
            if (value == null) {
                return null;
            }
            return LogLevel.from(value);
        });
    }

    /**
     * Get the level used for this logger.
     * <br>
     * The level is determined either by a concrete level set for this node, or the level of the parent.
     * @return A future that provides the current level
     */
    public @NotNull CompletableFuture<@NotNull LogLevel> getEffectiveLevel() {
        return getLevel().thenCompose(value -> {
            if (value != null) {
                @NotNull LogLevel l = value; // Satisfy the compiler about nullable annotations
                return CompletableFuture.completedFuture(l);
            }
            if (parent == null) {
                return CompletableFuture.completedFuture(defaultLevel);
            }
            // We know that parent must be non-null
            // because only the root node can have a null parent,
            // and it must have a level.
            return parent.getEffectiveLevel();
        });
    }

    /**
     * Log a message at the given level.
     * Messages below the logger's level are ignored immediately.
     *
     * @param msgLevel The log level of the message; never null
     * @param message  The log message; never null
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String message) {
        return getEffectiveLevel().thenCompose(level -> {
            if (msgLevel.priority() < level.priority()) {
                // Early exit for messages below the threshold
                return CompletableFuture.completedStage(null);
            }
            return logUnconditionally(msgLevel, message);
        });
    }

    /**
     * Log a formatted string at the given level.
     * Messages below the logger's level are ignored.
     *
     * @param msgLevel The log level of the message; never null
     * @param format  The log message; never null
     * @param args The arguments for the format string
     * @return A future to wait for completion
     */
    public @NotNull CompletableFuture<Void> log(@NotNull LogLevel msgLevel, @NotNull String format, Object... args) {
        // Note: We override the default implementation,
        // because we don't want to create the format string
        // if the message is ignored
        return getEffectiveLevel().thenCompose(level -> {
            if (msgLevel.priority() < level.priority()) {
                // Early exit for messages below the threshold
                return CompletableFuture.completedStage(null);
            }
            return logUnconditionally(msgLevel, String.format(format, args));
        });
    }

    // MARK: Internal functions

    private @NotNull CompletableFuture<Void> logUnconditionally(@NotNull LogLevel msgLevel, @NotNull String message) {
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
    public @NotNull HierarchicalLogger child(@NotNull String component) {
        if (LEVEL.equals(component)) {
            throw new IllegalArgumentException("The name '" + LEVEL + "' is reserved for the log level");
        }
        return new HierarchicalLogger(this, path().appending(component), storage());
    }

    /**
     * Creates a child logger under this logger hierarchy.
     * The child uses the given log level, instead of inheriting the parent's level.
     *
     * @param component The subcomponent name; never null
     * @param level The log level to set for the child
     * @return A new Logger instance representing the child
     */
    public @NotNull HierarchicalLogger child(@NotNull String component, @NotNull LogLevel level) {
        HierarchicalLogger child = child(component);
        child.setLevel(level).join();
        return child;
    }
}
