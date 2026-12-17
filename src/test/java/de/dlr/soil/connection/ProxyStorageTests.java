package de.dlr.soil.connection;

import de.dlr.soil.storage.InMemoryStorage;
import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.storage.CurrentStateStorage;

import java.time.Instant;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

public class ProxyStorageTests {

    @Test
    void testDeletion() throws ExecutionException, InterruptedException {
        ProxyStorage proxy = new ProxyStorage();

        CurrentStateStorage a = new CurrentStateStorage();
        CurrentStateStorage b = new CurrentStateStorage();
        CurrentStateStorage c = new CurrentStateStorage();

        proxy.registerStorage(a, Path.of("a"));
        proxy.registerStorage(b, Path.of("b"));
        proxy.registerStorage(c, Path.of("c"));

        Instant time = Instant.now();
        a.accept(Value.of(123), time).join();
        b.accept(Value.of(234), time).join();
        c.accept(Value.of(345), time).join();

        proxy.delete().join();
        Thread.sleep(500);

        SampleTree aTree = proxy.tree().get();
        assertNotNull(aTree);
        assertTrue(aTree.isEmpty());

        a.shutdown();
        b.shutdown();
        c.shutdown();
    }

    private static final Instant TIME = Instant.parse("2026-01-01T00:00:00Z");

    private static InMemoryStorage storage(Path... paths) {
        InMemoryStorage storage = new InMemoryStorage();
        for (Path path : paths) {
            storage.accept(Value.of(1), path, TIME).join();
        }
        return storage;
    }

    private static boolean hasSample(InMemoryStorage storage, Path path) {
        return storage.currentSample(path).join() != null;
    }

    @Test
    void testDeletionBelowMountPointWithDepth() {
        InMemoryStorage mounted = storage(Path.of("b"), Path.of("b", "c"));
        ProxyStorage proxy = new ProxyStorage();
        proxy.registerStorage(mounted, Path.of("x", "a"));

        proxy.delete(Path.of("x", "a", "b"), null, null, 0L, null).join();

        assertFalse(hasSample(mounted, Path.of("b")));
        assertTrue(hasSample(mounted, Path.of("b", "c")));
        mounted.shutdown();
    }

    @Test
    void testDeletionDepthAcrossMountPoints() {
        InMemoryStorage near = storage(Path.of(), Path.of("c"));
        InMemoryStorage far = storage(Path.of());
        ProxyStorage proxy = new ProxyStorage();
        proxy.registerStorage(near, Path.of("a", "b"));
        proxy.registerStorage(far, Path.of("a", "d", "e"));

        // Depth 1 below "a" includes "a.b", but not "a.b.c" or "a.d.e"
        proxy.delete(Path.of("a"), null, null, 1L, null).join();

        assertFalse(hasSample(near, Path.of()));
        assertTrue(hasSample(near, Path.of("c")));
        assertTrue(hasSample(far, Path.of()));
        near.shutdown();
        far.shutdown();
    }
}
