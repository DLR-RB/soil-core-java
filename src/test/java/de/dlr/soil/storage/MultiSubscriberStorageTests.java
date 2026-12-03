package de.dlr.soil.storage;


import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.subscriptions.StorageSubscription;
import de.dlr.soil.utils.TestReceiver;

import static org.junit.jupiter.api.Assertions.*;


public class MultiSubscriberStorageTests {

    @Test
    public void testMultipleSubscribersReceiving() {
        MultiSubscriberStorage storage = new MultiSubscriberStorage(new InMemoryStorage());

        TestReceiver aReceiver = new TestReceiver();
        TestReceiver bReceiver = new TestReceiver();
        TestReceiver cReceiver = new TestReceiver();
        StorageSubscription aSubscription = storage.createSubscription(aReceiver);
        StorageSubscription bSubscription = storage.createSubscription(bReceiver);
        StorageSubscription cSubscription = storage.createSubscription(cReceiver);

        aSubscription.subscribe(Path.of("a")).join();
        bSubscription.subscribe(Path.of("b")).join();
        cSubscription.subscribe(Path.of("c")).join();

        storage.accept(Value.of(123), Path.of("a", "b")).join();
        assertEquals(1, aReceiver.getCount().join());
        assertEquals(0, bReceiver.getCount().join());
        assertEquals(0, cReceiver.getCount().join());
        aReceiver.reset();

        storage.accept(Value.of(123), Path.of("b")).join();
        assertEquals(0, aReceiver.getCount().join());
        assertEquals(1, bReceiver.getCount().join());
        assertEquals(0, cReceiver.getCount().join());
        bReceiver.reset();

        storage.accept(Value.of(123), Path.of("c", "d", "e")).join();
        assertEquals(0, aReceiver.getCount().join());
        assertEquals(0, bReceiver.getCount().join());
        assertEquals(1, cReceiver.getCount().join());
        cReceiver.reset();
    }
}
