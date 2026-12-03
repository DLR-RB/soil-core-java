package de.dlr.soil.log;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.storage.CurrentStateStorage;

class LogStorage implements Storage {

    private final @NotNull CurrentStateStorage cache;

    private final AtomicInteger numberOfMessages = new AtomicInteger(0);

    public LogStorage() {
        this.cache = new CurrentStateStorage();
    }

    public void shutdown() {
        cache.shutdown();
    }

    @Override
    public @NotNull CompletableFuture<@NotNull SampleTree> tree(@NotNull Path path, @Nullable Instant start,
            @Nullable Instant end, @Nullable Long depth, @Nullable Long limitPerNode) {
        boolean isLevelRequest = isLogLevelRequest(path, start, end, depth, limitPerNode);
        if (isLevelRequest) {
            // For a log level path, we check the cache
            return cache.tree(path, start, end, depth, limitPerNode);
        }
        throw new UnsupportedOperationException("Tree called for path " + path);
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            // Insert samples at this node
            if (!tree.samples().isEmpty()) {
                accept(tree.samples(), path).join();
            }

            // Recursively insert children
            for (Map.Entry<String, SampleTree> entry : tree.children.entrySet()) {
                Path childPath = path.appending(entry.getKey());
                accept(entry.getValue(), childPath).join();
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull List<Sample> samples, @NotNull Path path) {
        List<String> components = path.getComponents();
        if (components.isEmpty() || !"level".equals(path.getComponents().getLast())) {
            numberOfMessages.addAndGet(samples.size());
            return CompletableFuture.completedFuture(null);
        }
        return cache.accept(samples, path); // Add new log levels to the cache
    }

    @Override
    public @NotNull CompletableFuture<Void> delete(@NotNull Path path, @Nullable Instant start, @Nullable Instant end,
            @Nullable Long depth, @Nullable Long limitPerNode) {
        throw new UnsupportedOperationException("Unimplemented method 'delete'");
    }

    /**
     * Check if a request is for a log level
     * @return ` true`, if the request is identified as a log level request
     */
    private boolean isLogLevelRequest(
            @NotNull Path path,
            @Nullable Instant start,
            @Nullable Instant end,
            @Nullable Long depth,
            @Nullable Long limitPerNode) {
        // A current value request targets only the specific path
        if (depth == null || depth != 0) {
            return false;
        }
        // A current value request wants exactly one sample
        if (limitPerNode == null || limitPerNode != 1) {
            return false;
        }
        // A current value request has neither a start nor an end
        if (start != null || end != null) {
            return false;
        }

        List<String> components = path.getComponents();
        // For a log level request the last path component is "level"
        if (components.isEmpty()) {
            return false;
        }
        return "level".equals(path.getComponents().getLast());
    }

    public void resetCounter() {
        numberOfMessages.set(0);
    }

    public int getNumberOfMessages() {
        return numberOfMessages.get();
    }
}

public class HierarchicalLogTest {

    @Test
    void testSingleLogger() throws InterruptedException {
        LogStorage logging = new LogStorage();
        Logger log = logging.logger("some", "path");
        log.setLevel(LogLevel.INFO).join();
        LogLevel level = log.getLevel().join();
        assertEquals(LogLevel.INFO, level);

        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(3, logging.getNumberOfMessages());

        logging.resetCounter();

        log.setLevel(LogLevel.WARN).join();
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(2, logging.getNumberOfMessages());

        logging.shutdown();
    }

    @Test
    void testHigherLevel() throws InterruptedException {
        LogStorage logging = new LogStorage();
        Logger parent = logging.logger("some");
        Logger log = parent.child("path");

        // Note: Default log level is warning
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(2, logging.getNumberOfMessages());

        logging.resetCounter();

        parent.setLevel(LogLevel.INFO);
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(3, logging.getNumberOfMessages());

        logging.shutdown();
    }

    @Test
    void overrideWithLowerLevel() throws InterruptedException {
        LogStorage logging = new LogStorage();
        Logger parent = logging.logger("some");
        Logger log = parent.child("path");

        // Note: Default log level is warning
        parent.setLevel(LogLevel.INFO);
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(3, logging.getNumberOfMessages());

        logging.resetCounter();

        log.setLevel(LogLevel.WARN);
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message").join();
        Thread.sleep(50);
        assertEquals(2, logging.getNumberOfMessages());

        logging.shutdown();
    }
}
