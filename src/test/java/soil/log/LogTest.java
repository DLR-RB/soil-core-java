package soil.log;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import soil.components.Receiver;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;

import org.jetbrains.annotations.NotNull;

class LogReceiver implements Receiver {

    volatile int numberOfMessages = 0;

    @Override
    public CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.runAsync(() -> {
            // Insert samples at this node
            if (!tree.samples().isEmpty()) {
                receive(tree.samples(), path).join();
            }

            // Recursively insert children
            for (Map.Entry<String, SampleTree> entry : tree.children().entrySet()) {
                Path childPath = path.appending(entry.getKey());
                receive(entry.getValue(), childPath).join();
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull List<Sample> samples, @NotNull Path path) {
        for (Sample sample: samples) {
            System.out.println(path + ": " + sample);
            numberOfMessages += 1;
        }
        return CompletableFuture.completedFuture(null);
    }

    public void resetCounter() {
        numberOfMessages = 0;
    }

}

public class LogTest {

    @Test
    void testEncodeDecodeWithNullValue() {
        LogReceiver logging = new LogReceiver();
        Logger log = logging.logger(LogLevel.INFO, "some", "path");

        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message");
        assertEquals(3, logging.numberOfMessages);

        logging.resetCounter();

        log.setLevel(LogLevel.WARN);
        log.error("An error");
        log.warn("A warning");
        log.info("An info message");
        log.debug("A debug message");
        assertEquals(2, logging.numberOfMessages);
    }
}
