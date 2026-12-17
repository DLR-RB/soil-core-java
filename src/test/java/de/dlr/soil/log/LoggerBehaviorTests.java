package de.dlr.soil.log;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoggerBehaviorTests {

    @Test
    void childWithLevelSetsLevel() {
        LogStorage storage = new LogStorage();
        HierarchicalLogger root = new HierarchicalLogger(storage);
        HierarchicalLogger child = root.child("component", LogLevel.DEBUG);
        assertEquals(LogLevel.DEBUG, child.getLevel().join());
        assertEquals(LogLevel.DEBUG, child.getEffectiveLevel().join());
        // The parent is not affected
        assertNull(root.getLevel().join());
        storage.shutdown();
    }

    @Test
    void removingLevelFallsBackToParentAndDefault() {
        LogStorage storage = new LogStorage();
        HierarchicalLogger root = new HierarchicalLogger(storage);
        HierarchicalLogger child = root.child("component");
        root.setLevel(LogLevel.INFO).join();
        assertEquals(LogLevel.INFO, child.getEffectiveLevel().join());
        root.setLevel(null).join();
        assertEquals(HierarchicalLogger.defaultLevel, root.getEffectiveLevel().join());
        assertEquals(HierarchicalLogger.defaultLevel, child.getEffectiveLevel().join());
        storage.shutdown();
    }

    @Test
    void childNamedLevelIsRejected() {
        LogStorage storage = new LogStorage();
        HierarchicalLogger root = new HierarchicalLogger(storage);
        assertThrows(IllegalArgumentException.class, () -> root.child("level"));
        storage.shutdown();
    }

    @Test
    void emptyOptionalLoggerIgnoresEverything() {
        OptionalLogger logger = new OptionalLogger();
        assertDoesNotThrow(() -> logger.error("message").join());
        assertDoesNotThrow(() -> logger.setLevel(LogLevel.DEBUG).join());
        assertNotNull(logger.child("x"));
        assertNotNull(logger.receiver());
        assertEquals(NoLogger.get().getLevel().join(), logger.getLevel().join());
    }

    @Test
    void optionalLoggerForwardsToLogger() {
        LogStorage storage = new LogStorage();
        OptionalLogger logger = new OptionalLogger(new HierarchicalLogger(storage));
        logger.setLevel(LogLevel.INFO).join();
        assertEquals(LogLevel.INFO, logger.getLevel().join());
        storage.shutdown();
    }

    @Test
    void testWarningLevelName() {
        assertEquals("warning", LogLevel.WARN.toString());
        assertEquals(LogLevel.WARN, LogLevel.from("warning"));
        // Written by version 1.6.0 and earlier
        assertEquals(LogLevel.WARN, LogLevel.from("warn"));
        assertNull(LogLevel.from("unknown"));
    }
}
