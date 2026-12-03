package de.dlr.soil.connection;

import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.debug.PrintingConnection;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.storage.ObservingStorage;
import de.dlr.soil.utils.BidirectionalConnection;
import de.dlr.soil.utils.TestReceiver;

import static org.junit.jupiter.api.Assertions.*;


public class HostedObservableStorageTests {

    @Test
    public void testSubscription() throws InterruptedException {
        InMemoryStorage storage = new InMemoryStorage();
        ObservingStorage observingStorage = new ObservingStorage(storage);

        BidirectionalConnection connections = new BidirectionalConnection();
        MessageConnection one = connections.one.apply(new JsonEncoding());
        MessageConnection two = connections.two.apply(new JsonEncoding());
        two = new PrintingConnection(two);
        HostedObservableStorage hosted = new HostedObservableStorage(observingStorage, one);

        RemoteObservableStorage remote = new RemoteObservableStorage(two);

        TestReceiver receiver = new TestReceiver();
        remote.setReceiver(receiver).join();

        remote.subscribe(Path.of("a", "b")).join();
        remote.accept(Value.of(123), Path.of("a", "b")).join();
        Thread.sleep(100);
        int value = receiver.getCount().join();
        assertEquals(1, value);
    }
}
