package soil.components;

import java.time.Instant;
import soil.primitives.Path;
import soil.primitives.SampleTree;
import org.junit.jupiter.api.Test;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import static org.junit.jupiter.api.Assertions.*;

class AsyncProviderTest {

    static class TestProvider implements Provider {
        @Override
        public CompletableFuture<SampleTree> tree(Path path, Instant start, Instant end, Long depth, Long limit) {
            Executor executor = runnable -> Thread.ofVirtual().start(runnable);
            return CompletableFuture.supplyAsync(() -> new SampleTree(), executor);
        }
    }

    @Test
    void testProviderTreeAsync() throws Exception {
        Provider provider = new TestProvider();
        CompletableFuture<SampleTree> future = provider.tree(new Path("sensor"), null, null, null, null);

        SampleTree tree = future.join();
        assertNotNull(tree);
        assertTrue(tree.isEmpty());
    }
}
