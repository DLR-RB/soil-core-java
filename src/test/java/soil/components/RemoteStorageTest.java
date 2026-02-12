package soil.components;

import java.time.Duration;
import java.time.Instant;

import soil.connection.HostedObservableStorage;
import soil.connection.HostedStorage;
import soil.connection.RemoteObservableStorage;
import soil.connection.RemoteStorage;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.Value;
import soil.storage.InMemoryStorage;
import soil.storage.ObservingStorage;
import soil.stream.SyncByteLengthFraming;
import soil.transport.JsonEncoding;
import soil.transport.MessageConnection;
import soil.utils.BidirectionalConnection;
import soil.utils.BidirectionalStream;
import soil.utils.InstantAssertions;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

class RemoteStorageTest {

    @Test
    void testValue() throws Exception {
        // Create a bidirectional connection
        BidirectionalConnection connection = new BidirectionalConnection();

        // Wrap one side with JSON encoding and connect RemoteStorage
        MessageConnection connectionToRemote = connection.one.apply(new JsonEncoding());
        RemoteStorage connectedRemote = new RemoteStorage(connectionToRemote);

        // Wrap the other side with JSON encoding and connect HostedStorage
        MessageConnection connectionToClient = connection.two.apply(new JsonEncoding());
        HostedStorage connectedClient = new HostedStorage(new InMemoryStorage(), connectionToClient);

        // Send value to Bob
        Instant now = Instant.now();
        Path path = new Path("a", "b");

        connectedRemote.receive(new Value.IntegerValue(123), path, now).get(1, TimeUnit.SECONDS);

        // Check counters
        assertEquals(1, connection.one.getSentMessages());
        assertEquals(1, connection.two.getReceivedMessages());
        connection.resetCounters();

        // Wait for data to be saved on client side
        Thread.sleep(100); // milliseconds

        // Check value on client's side (Bob)
        Sample sample1 = connectedClient.currentSample(path).get(1, TimeUnit.SECONDS);
        assertNotNull(sample1);
        assertEquals(123, sample1.value().integerValue());
        InstantAssertions.assertInstantClose(now, sample1.timestamp(), Duration.ofMillis(1));

        // Check value on remote's side (Alice)
        Sample sample2 = connectedRemote.currentSample(path).get(1, TimeUnit.SECONDS);
        assertNotNull(sample2);
        assertEquals(123, sample2.value().integerValue());
        InstantAssertions.assertInstantClose(now, sample2.timestamp(), Duration.ofMillis(1));

        // Wait for propagation
        Thread.sleep(100);

        // Check counters again
        assertEquals(1, connection.one.getSentMessages());
        assertEquals(1, connection.one.getReceivedMessages());
        assertEquals(1, connection.two.getSentMessages());
        assertEquals(1, connection.two.getReceivedMessages());
        connection.resetCounters();

        // Delete sample on Alice's side
        connectedRemote.delete(path, null, null, 0l).get(1, TimeUnit.SECONDS);

        // Wait for propagation
        Thread.sleep(100);

        // Check counters after deletion
        assertEquals(1, connection.one.getSentMessages());
        assertEquals(1, connection.two.getReceivedMessages());
        connection.resetCounters();

        // Check that no value is present on Bob's side
        List<Sample> allClientSamples = connectedClient.samples(path).get(1, TimeUnit.SECONDS);
        assertTrue(allClientSamples.isEmpty());

        // Check that no value is present on Alice's side
        List<Sample> allRemoteSamples = connectedRemote.samples(path).get(1, TimeUnit.SECONDS);
        assertTrue(allRemoteSamples.isEmpty());

        // Wait for propagation
        Thread.sleep(100);

        // Final counters
        assertEquals(1, connection.one.getSentMessages());
        assertEquals(1, connection.one.getReceivedMessages());
        assertEquals(1, connection.two.getSentMessages());
        assertEquals(1, connection.two.getReceivedMessages());
        connection.resetCounters();
    }

    @Test
    void testByteStream() throws Exception {

        // Create bidirectional stream
        BidirectionalStream connection = new BidirectionalStream();

        // --- Remote side ---
        ObservingStorage remoteStorage = new ObservingStorage(new InMemoryStorage());

        var connectionToLocal = connection.one
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        HostedObservableStorage remoteConnectionToLocal = new HostedObservableStorage(remoteStorage, connectionToLocal);

        assertEquals(0, remoteConnectionToLocal.numberOfSubscriptions());

        // --- Local side ---
        InMemoryStorage localStorage = new InMemoryStorage();

        var connectionToRemote = connection.two
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        RemoteObservableStorage localConnectionToRemote = new RemoteObservableStorage(connectionToRemote);

        Subscription subscription = localConnectionToRemote.subscribe(localStorage);

        // Subscribe to the target path
        Path path = new Path("a", "b");
        Instant now = Instant.now();

        subscription.include(path, 0l).join();

        // --- Verify byte counts for subscription message ---
        {
            String json =
                    "{\"type\":3,\"depth\":0,\"id\":1,\"path\":[\"a\",\"b\"]}";

            int messageLength =
                    json.getBytes(StandardCharsets.UTF_8).length;

            long rCount = connection.one.getReceivedBytes();

            assertEquals(messageLength + 4, rCount);
            assertEquals(0, connection.one.getSentBytes());
            assertEquals(0, connection.two.getReceivedBytes());

            long sCount = connection.two.getSentBytes();
            assertEquals(messageLength + 4, sCount);

            connection.resetCounters();
        }

        // Wait for propagation
        Thread.sleep(100);

        assertEquals(1, remoteConnectionToLocal.numberOfSubscriptions());

        // --- Send data to remote ---
        localConnectionToRemote.receive(new Value.IntegerValue(123), path, now).join();

        // Swift: Task.sleep(0.01)
        Thread.sleep(10);

        // --- Verify echoed subscription bytes ---
        {
            String json = "{\"path\":[\"a\",\"b\"],\"samples\":[{\"valueType\": 2, \"value\": 123,\"timestamp\":792080931}]}";

            int messageLength = json.getBytes(StandardCharsets.UTF_8).length + 4;

            long r1 = connection.one.getReceivedBytes();
            long s1 = connection.one.getSentBytes();
            long r2 = connection.two.getReceivedBytes();
            long s2 = connection.two.getSentBytes();

            assertTrue(r1 >= messageLength);
            assertTrue(r1 <= messageLength + 9);
            assertTrue(r2 >= messageLength);
            assertTrue(r2 <= messageLength + 9);

            assertEquals(r1, s2);
            assertEquals(r2, s1);

            connection.resetCounters();
        }

        // --- Verify value exists locally (echoed back) ---
        {
            Sample sample =
                    localStorage.currentSample(path).join();

            assertNotNull(sample);
            assertEquals(
                    new Value.IntegerValue(123),
                    sample.value()
            );

            InstantAssertions.assertInstantClose(now, sample.timestamp(), Duration.ofMillis(1));
        }
    }
}
