package de.dlr.soil.connection;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.storage.CurrentStateStorage;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ExecutionException;


public class ProxyProviderTests {

    @Test
    public void testCombineProviders() throws InterruptedException, ExecutionException {
        ProxyProvider proxy = new ProxyProvider();

        Instant time = Instant.now();

        CurrentStateStorage a = new CurrentStateStorage();
        CurrentStateStorage b = new CurrentStateStorage();
        CurrentStateStorage c = new CurrentStateStorage();

        proxy.registerProvider(a, Path.of("a"));
        proxy.registerProvider(b, Path.of("b"));
        proxy.registerProvider(c, Path.of("c"));

        a.accept(Value.of(123), time).get();
        b.accept(Value.of(234), time).get();
        c.accept(Value.of(345), time).get();

        SampleTree aTree = proxy.tree().get();
        SampleTree expected = new SampleTree(Map.of(
                "a", new SampleTree(Value.of(123), time),
                "b", new SampleTree(Value.of(234), time),
                "c", new SampleTree(Value.of(345), time)
        ));

        assertNotNull(aTree);
        assertEquals(expected, aTree);

        a.shutdown();
        b.shutdown();
        c.shutdown();
    }

    @Test
    void testCorrectDepth() throws InterruptedException, ExecutionException {
        ProxyProvider proxy = new ProxyProvider();
        Instant time = Instant.now();
        CurrentStateStorage a = new CurrentStateStorage();
        proxy.registerProvider(a, Path.of("a"));
        a.accept(Value.of(123), Path.of("b"), time).get();

        SampleTree tree = proxy.tree(Path.of("a"), null, null, 1L, 1L).get();
        SampleTree expected = new SampleTree(Map.of("b", new SampleTree(Value.of(123), time)));
        assertNotNull(tree);
        assertEquals(expected, tree);

        a.shutdown();
    }

    @Test
    void testZeroDepthAtPath() throws ExecutionException, InterruptedException {
        ProxyProvider proxy = new ProxyProvider();
        Instant time = Instant.now();
        CurrentStateStorage a = new CurrentStateStorage();
        proxy.registerProvider(a, Path.of("a"));
        a.accept(Value.of(123), Path.of("b"), time).get();

        SampleTree tree = proxy.tree(Path.of("a", "b"), null, null, 0L, 1L).get();
        SampleTree expected = new SampleTree(Value.of(123), time);
        assertNotNull(tree);
        assertEquals(expected, tree);

        a.shutdown();
    }

    @Test
    void testDeeperProviderReplacesHigherProvider() throws ExecutionException, InterruptedException {
        // Check that a provider at a deeper path (a.b.c) overwrites data from a higher path ("a"),
        // even if the deeper provider doesn't have data
        ProxyProvider proxy = new ProxyProvider();
        Instant time = Instant.now();
        CurrentStateStorage a = new CurrentStateStorage();
        proxy.registerProvider(a, Path.of("a"));
        a.accept(Value.of(123), Path.of("b", "c"), time).get();

        CurrentStateStorage ab = new CurrentStateStorage();
        proxy.registerProvider(ab, Path.of("a", "b"));

        // Here we expect the tree to be empty, because the provider a.b has no data for a.b.c,
        // even though provider a has some
        SampleTree tree = proxy.tree(Path.of("a"), null, null, 2L, 1L).get();
        assertNotNull(tree);
        assertTrue(tree.isEmpty());

        a.shutdown();
        ab.shutdown();
    }
}
