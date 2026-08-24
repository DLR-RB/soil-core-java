package soil.connection;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import soil.data.Path;
import soil.data.SampleTree;
import soil.data.Value;
import soil.storage.CurrentStateStorage;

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
        assertEquals(aTree, expected);

        a.shutdown();
        b.shutdown();
        c.shutdown();
    }
}
