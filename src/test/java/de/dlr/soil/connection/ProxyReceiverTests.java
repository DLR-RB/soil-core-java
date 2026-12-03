package de.dlr.soil.connection;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class ProxyReceiverTests {

    private static class TestReceiver implements Receiver {

        public @Nullable SampleTree tree;
        public @Nullable Path path;

        @Override
        public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
            this.tree = tree;
            this.path = path;
            return CompletableFuture.completedFuture(null);
        }

        public void reset() {
            tree = null;
            path = null;
        }
    }

    @Test
    public void testSeparatePaths() throws InterruptedException, ExecutionException {
        ProxyReceiver proxy = new ProxyReceiver();

        TestReceiver a = new TestReceiver();
        TestReceiver b = new TestReceiver();
        TestReceiver c = new TestReceiver();

        proxy.registerReceiver(a, Path.of("a"));
        proxy.registerReceiver(b, Path.of("b"));
        proxy.registerReceiver(c, Path.of("c", "d"));

        proxy.accept(Value.of(123), Path.of("a")).get();

        assertNotNull(a.tree);
        assertEquals(a.tree, new SampleTree(Value.of(123)));
        assertNotNull(a.path);
        assertEquals(a.path, Path.empty());
        assertNull(b.tree);
        assertNull(b.path);
        assertNull(c.tree);
        assertNull(c.path);

        a.reset();

        proxy.accept(Value.of(123), Path.of("b")).get();

        assertNull(a.tree);
        assertNull(a.path);
        assertNotNull(b.tree);
        assertEquals(b.tree, new SampleTree(Value.of(123)));
        assertNotNull(b.path);
        assertEquals(b.path, Path.empty());
        assertNull(c.tree);
        assertNull(c.path);

        b.reset();

        proxy.accept(Value.of(123), Path.of("c", "d")).get();

        assertNull(a.tree);
        assertNull(a.path);
        assertNull(b.tree);
        assertNull(b.path);
        assertNotNull(c.tree);
        assertEquals(c.tree, new SampleTree(Value.of(123)));
        assertNotNull(c.path);
        assertEquals(c.path, Path.empty());

        c.reset();

        proxy.accept(Value.of(123), Path.of("c")).get();

        assertNull(a.tree);
        assertNull(a.path);
        assertNull(b.tree);
        assertNull(b.path);
        assertNull(c.tree);
        assertNull(c.path);

        proxy.accept(Value.of(123), Path.of("a", "b")).get();

        assertNotNull(a.tree);
        assertEquals(a.tree, new SampleTree(Value.of(123)));
        assertNotNull(a.path);
        assertEquals(a.path, Path.of("b"));
        assertNull(b.tree);
        assertNull(b.path);
        assertNull(c.tree);
        assertNull(c.path);

        a.reset();
    }

    @Test
    public void testNestedReceivers() throws ExecutionException, InterruptedException {
        ProxyReceiver proxy = new ProxyReceiver();

        TestReceiver a = new TestReceiver();
        TestReceiver b = new TestReceiver();

        proxy.registerReceiver(a, Path.of("a"));
        proxy.registerReceiver(b, Path.of("a", "b"));

        proxy.accept(Value.of(123), Path.of("a")).get();

        assertNotNull(a.tree);
        assertEquals(a.tree, new SampleTree(Value.of(123)));
        assertNotNull(a.path);
        assertEquals(a.path, Path.empty());
        assertNull(b.tree);
        assertNull(b.path);

        a.reset();

        proxy.accept(Value.of(123), Path.of("a", "b")).get();

        assertNotNull(a.tree);
        assertEquals(a.tree, new SampleTree(Value.of(123)));
        assertNotNull(a.path);
        assertEquals(a.path, Path.of("b"));
        assertNotNull(b.tree);
        assertEquals(b.tree, new SampleTree(Value.of(123)));
        assertNotNull(b.path);
        assertEquals(b.path, Path.empty());

        a.reset();
        b.reset();

        proxy.accept(Value.of(123), Path.of("a", "b", "c")).get();

        assertNotNull(a.tree);
        assertEquals(a.tree, new SampleTree(Value.of(123)));
        assertNotNull(a.path);
        assertEquals(a.path, Path.of("b", "c"));
        assertNotNull(b.tree);
        assertEquals(b.tree, new SampleTree(Value.of(123)));
        assertNotNull(b.path);
        assertEquals(b.path, Path.of("c"));

        a.reset();
        b.reset();
    }
}
