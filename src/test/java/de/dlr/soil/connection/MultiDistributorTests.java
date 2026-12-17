package de.dlr.soil.connection;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Value;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MultiDistributorTests {

    private static Receiver counting(AtomicInteger count) {
        return (tree, path) -> {
            count.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        };
    }

    @Test
    void testReceiversCanBeChangedForAllConstructors() {
        AtomicInteger count = new AtomicInteger();
        Receiver first = counting(count);
        for (MultiDistributor distributor : List.of(
                new MultiDistributor(),
                new MultiDistributor(first),
                new MultiDistributor(List.of(first)))) {
            Receiver added = counting(count);
            distributor.addReceiver(first);
            distributor.addReceiver(added);
            distributor.addReceiver(added);

            count.set(0);
            distributor.accept(Value.of(1)).join();
            assertEquals(2, count.get());

            distributor.removeReceiver(first);
            count.set(0);
            distributor.accept(Value.of(1)).join();
            assertEquals(1, count.get());
        }
    }
}
