package de.dlr.soil.connection;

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
}
