package soil.components;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import static org.junit.jupiter.api.Assertions.*;

class AsyncReceiverTest {

    static class TestReceiver implements Receiver {
        @Override
        public CompletableFuture<Void> receive(List<Sample> samples, Path path) {
            Executor executor = runnable -> Thread.ofVirtual().start(runnable);
            return CompletableFuture.runAsync(() -> {
                // Simulate async storing
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}
            }, executor);
        }
    }

    @Test
    void testReceiveCompletes() {
        Receiver receiver = new TestReceiver();
        Sample sample = new Sample(new Value.IntegerValue(5));
        CompletableFuture<Void> future = receiver.receive(List.of(sample), new Path("sensor"));

        assertDoesNotThrow(() -> future.join());
        assertTrue(future.isDone());
    }
}
