package de.dlr.soil.subscriptions;

import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.storage.CurrentStateStorage;
import de.dlr.soil.storage.ObservingStorage;

import static org.junit.jupiter.api.Assertions.*;

public class SubscriptionProxyTests {

    @Test
    public void testSeparateSubscriptions() {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        assertFalse(storage.isSubscribed(Path.of()));

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        assertFalse(storage.isSubscribed(Path.of()));
        assertFalse(subscriptionA.isSubscribed(Path.of()));
        assertFalse(subscriptionB.isSubscribed(Path.of()));

        subscriptionA.subscribe(Path.of("a"), 2L).join();
        assertFalse(subscriptionA.isSubscribed(Path.of()));
        assertTrue(subscriptionA.isSubscribed(Path.of("a")));
        assertTrue(subscriptionA.isSubscribed(Path.of("a", "b")));
        assertTrue(subscriptionA.isSubscribed(Path.of("a", "b", "c")));
        assertFalse(subscriptionA.isSubscribed(Path.of("a", "b", "c", "d")));

        assertFalse(subscriptionB.isSubscribed(Path.of()));
        assertFalse(subscriptionB.isSubscribed(Path.of("a")));
        assertFalse(subscriptionB.isSubscribed(Path.of("a", "b")));
        assertFalse(subscriptionB.isSubscribed(Path.of("a", "b", "c")));
        assertFalse(subscriptionB.isSubscribed(Path.of("a", "b", "c", "d")));

        assertFalse(storage.isSubscribed(Path.of()));
        assertTrue(storage.isSubscribed(Path.of("a")));
        assertTrue(storage.isSubscribed(Path.of("a", "b")));
        assertTrue(storage.isSubscribed(Path.of("a", "b", "c")));
        assertFalse(storage.isSubscribed(Path.of("a", "b", "c", "d")));

        storage.accept(Value.of(123), Path.of("a", "b")).join();
        assertNotNull(storage.currentSample(Path.of("a", "b")).join());
        assertNotNull(storageA.currentSample(Path.of("a", "b")).join());
        assertNull(storageB.currentSample(Path.of("a", "b")).join());
    }

    /**
     * Check that overlapping subscriptions show data for all components
     */
    @Test
    public void testOverlappingSubscriptions() throws InterruptedException {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        Path pathA = Path.of("a");
        Path pathAB = pathA.appending("b");
        Path pathABC = pathAB.appending("c");
        Path pathABCD = pathABC.appending("d");

        subscriptionA.subscribe(pathA, 2L).join();
        subscriptionB.subscribe(pathAB, 2L).join();

        assertFalse(subscriptionA.isSubscribed(Path.of()));
        assertTrue(subscriptionA.isSubscribed(pathA));
        assertTrue(subscriptionA.isSubscribed(pathAB));
        assertTrue(subscriptionA.isSubscribed(pathABC));
        assertFalse(subscriptionA.isSubscribed(pathABCD));

        assertFalse(subscriptionB.isSubscribed(Path.of()));
        assertFalse(subscriptionB.isSubscribed(pathA));
        assertTrue(subscriptionB.isSubscribed(pathAB));
        assertTrue(subscriptionB.isSubscribed(pathABC));
        assertTrue(subscriptionB.isSubscribed(pathABCD));

        assertFalse(storage.isSubscribed(Path.of()));
        assertTrue(storage.isSubscribed(pathA));
        assertTrue(storage.isSubscribed(pathAB));
        assertTrue(storage.isSubscribed(pathABC));
        assertTrue(storage.isSubscribed(pathABCD));

        storage.accept(Value.of(123), pathA).join();
        assertNotNull(storage.currentSample(pathA).join());
        assertNotNull(storageA.currentSample(pathA).join());
        assertNull(storageB.currentSample(pathA).join());

        storage.accept(Value.of(123), pathAB).join();
        assertNotNull(storage.currentSample(pathAB).join());
        assertNotNull(storageA.currentSample(pathAB).join());
        assertNotNull(storageB.currentSample(pathAB).join());

        storage.accept(Value.of(123), pathABC).join();
        assertNotNull(storage.currentSample(pathABC).join());
        assertNotNull(storageB.currentSample(pathABC).join());
        assertNotNull(storageA.currentSample(pathABC).join());

        storage.accept(Value.of(123), pathABCD).join();
        assertNotNull(storage.currentSample(pathABCD).join());
        assertNull(storageA.currentSample(pathABCD).join());
        assertNotNull(storageB.currentSample(pathABCD).join());
    }

    /**
     * Check that a subscription rule already covered by another rule is not
     * sent to the observable.
     */
    @Test
    public void testCompletelyCoveredSubscriptions() {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        Path pathA = Path.of("a");
        Path pathAB = pathA.appending("b");
        Path pathABC = pathAB.appending("c");
        Path pathABCD = pathABC.appending("d");

        // To test coverage, we register the inclusions, were the one for B is covered by the one for A,
        // and then manually remove the rule for A. If B is still subscribed, then the rule was transmitted,
        // and we fail

        subscriptionA.subscribe(pathA, 3L).join();
        subscriptionB.subscribe(pathAB, 2L).join(); // Covered by A, so shouldn't be sent

        assertTrue(storage.isSubscribed(pathA));
        assertTrue(storage.isSubscribed(pathAB));
        assertTrue(storage.isSubscribed(pathABC));
        assertTrue(storage.isSubscribed(pathABCD));

        // Remove the rule manually
        // We don't expect the covered rule to exist, so all rules should be removed
        storage.deleteRules(pathA, 0L);
        assertFalse(storage.isSubscribed(pathA));
        assertFalse(storage.isSubscribed(pathAB));
        assertFalse(storage.isSubscribed(pathABC));
        assertFalse(storage.isSubscribed(pathABCD));

        // Add the rule again
        storage.subscribe(pathA, 3L).join();
        assertTrue(storage.isSubscribed(pathA));
        assertTrue(storage.isSubscribed(pathAB));
        assertTrue(storage.isSubscribed(pathABC));
        assertTrue(storage.isSubscribed(pathABCD));

        // Delete the rule for A
        // Now we expect the previously covered rule to be present
        subscriptionA.deleteRules(pathA, 0L).join();
        assertFalse(storage.isSubscribed(pathA));
        assertTrue(storage.isSubscribed(pathAB));
        assertTrue(storage.isSubscribed(pathABC));
        assertTrue(storage.isSubscribed(pathABCD));
        // A has no subscriptions
        assertFalse(subscriptionA.isSubscribed(pathA));
        assertFalse(subscriptionA.isSubscribed(pathAB));
        assertFalse(subscriptionA.isSubscribed(pathABC));
        assertFalse(subscriptionA.isSubscribed(pathABCD));
        // B is subscribed to AB with depth 2
        assertFalse(subscriptionB.isSubscribed(pathA));
        assertTrue(subscriptionB.isSubscribed(pathAB));
        assertTrue(subscriptionB.isSubscribed(pathABC));
        assertTrue(subscriptionB.isSubscribed(pathABCD));
    }

    /**
     * Test if exclusions on one subscription
     * still allow reception for other subscriptions
     */
    @Test
    public void testExclusions() {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        Path pathA = Path.of("a");
        Path pathAB = pathA.appending("b");
        Path pathABC = pathAB.appending("c");
        Path pathABCD = pathABC.appending("d");

        subscriptionA.subscribe(pathA, 3L).join();
        subscriptionB.subscribe(pathA, 3L).join();
        subscriptionB.unsubscribe(pathAB, 2L).join();

        // Both A and B should receive on path A
        storage.accept(Value.of(123), pathA).join();
        assertNotNull(storage.currentSample(pathA).join());
        assertNotNull(storageA.currentSample(pathA).join());
        assertNotNull(storageB.currentSample(pathA).join());

        // Only A should receive on all other paths
        storage.accept(Value.of(123), pathAB).join();
        assertNotNull(storage.currentSample(pathAB).join());
        assertNotNull(storageA.currentSample(pathAB).join());
        assertNull(storageB.currentSample(pathAB).join());

        storage.accept(Value.of(123), pathABC).join();
        assertNotNull(storage.currentSample(pathABC).join());
        assertNotNull(storageA.currentSample(pathABC).join());
        assertNull(storageB.currentSample(pathABC).join());

        storage.accept(Value.of(123), pathABCD).join();
        assertNotNull(storage.currentSample(pathABCD).join());
        assertNotNull(storageA.currentSample(pathABCD).join());
        assertNull(storageB.currentSample(pathABCD).join());
    }

    /**
     * Test if removal of a subscription still allows
     * other subscriptions to work
     */
    @Test
    public void testSubscriptionRemoval() {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        Path pathA = Path.of("a");
        Path pathAB = pathA.appending("b");
        Path pathABC = pathAB.appending("c");

        subscriptionA.subscribe(pathA, 3L).join();
        subscriptionB.subscribe(pathA, 3L).join();
        subscriptionB.unsubscribe(pathAB, 2L).join();
        proxy.removeSubscription(subscriptionB).join();

        // Only A should receive on all paths
        storage.accept(Value.of(123), pathA).join();
        assertNotNull(storage.currentSample(pathA).join());
        assertNotNull(storageA.currentSample(pathA).join());
        assertNull(storageB.currentSample(pathA).join());

        storage.accept(Value.of(123), pathAB).join();
        assertNotNull(storage.currentSample(pathAB).join());
        assertNotNull(storageA.currentSample(pathAB).join());
        assertNull(storageB.currentSample(pathAB).join());

        storage.accept(Value.of(123), pathABC).join();
        assertNotNull(storage.currentSample(pathABC).join());
        assertNotNull(storageA.currentSample(pathABC).join());
        assertNull(storageB.currentSample(pathABC).join());
    }

    /**
     * Test if removal of a subscription with higher depth
     * keeps subscriptions at lower depth
     */
    @Test
    public void testKeepLowerSubscriptionDepth() {
        ObservingStorage storage = new ObservingStorage(new CurrentStateStorage());
        SubscriptionProxy proxy = new SubscriptionProxy(storage);

        CurrentStateStorage storageA = new CurrentStateStorage();
        CurrentStateStorage storageB = new CurrentStateStorage();

        Subscription subscriptionA = proxy.createSubscription(storageA);
        Subscription subscriptionB = proxy.createSubscription(storageB);

        Path pathA = Path.of("a");
        Path pathAB = pathA.appending("b");
        Path pathABC = pathAB.appending("c");
        Path pathABCD = pathABC.appending("d");

        subscriptionA.subscribe(pathAB, 1L).join();
        subscriptionB.subscribe(pathA, 3L).join();
        proxy.removeSubscription(subscriptionB).join();

        // Only A should receive on all paths
        storage.accept(Value.of(123), pathA).join();
        assertNotNull(storage.currentSample(pathA).join());
        assertNull(storageA.currentSample(pathA).join());
        assertNull(storageB.currentSample(pathA).join());

        storage.accept(Value.of(123), pathAB).join();
        assertNotNull(storage.currentSample(pathAB).join());
        assertNotNull(storageA.currentSample(pathAB).join());
        assertNull(storageB.currentSample(pathAB).join());

        storage.accept(Value.of(123), pathABC).join();
        assertNotNull(storage.currentSample(pathABC).join());
        assertNotNull(storageA.currentSample(pathABC).join());
        assertNull(storageB.currentSample(pathABC).join());

        storage.accept(Value.of(123), pathABCD).join();
        assertNotNull(storage.currentSample(pathABCD).join());
        assertNull(storageA.currentSample(pathABCD).join());
        assertNull(storageB.currentSample(pathABCD).join());
    }
}

