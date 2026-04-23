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
import soil.storage.ObservingStorage;
import soil.stream.SyncByteLengthFraming;
import soil.transport.MessageConnection;
import soil.transport.json.JsonEncoding;
import soil.utils.BidirectionalConnection;
import soil.utils.BidirectionalStream;
import soil.utils.InstantAssertions;
import soil.utils.TestStorage;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.nio.charset.StandardCharsets;

class RemoteStorageTest {

    private static <T> T waitUntilChanged(T initialValue, Supplier<T> supplier) throws InterruptedException {
        T current;
        int tries = 10;
        while (tries > 0) {
            current = supplier.get();

            if (!Objects.equals(current, initialValue)) {
                return current;
            }

            Thread.sleep(50); // polling interval
            tries -= 1;
        }
        return initialValue;
    }

    @Test
    void testClientStorageAndDeletion() throws Exception {
        // Create a bidirectional connection
        BidirectionalConnection connection = new BidirectionalConnection();

        // Client: Wrap one side with JSON encoding and connect RemoteStorage
        MessageConnection connectionToRemote = connection.one.apply(new JsonEncoding());
        RemoteStorage connectedRemote = new RemoteStorage(connectionToRemote, Duration.ofSeconds(2));

        // Server: Wrap the other side with JSON encoding and connect HostedStorage
        MessageConnection connectionToClient = connection.two.apply(new JsonEncoding());
        TestStorage serverStorage = new TestStorage();
        HostedStorage connectedClient = new HostedStorage(serverStorage, connectionToClient);

        // Send value (client -> server)
        Instant now = Instant.now();
        Path path = new Path("a", "b");

        connectedRemote.receive(Value.of(123), path, now).join();
        assertTrue(serverStorage.waitForWrite());
        serverStorage.resetWaiting();

        // Check counters
        {
            long sent = waitUntilChanged(0, connection.one::getSentMessages);
            assertEquals(1, sent);
            long received = waitUntilChanged(0, connection.two::getReceivedMessages);
            assertEquals(1, received);
            connection.resetCounters();
        }

        // Check value exists on server
        Sample sample1 = connectedClient.currentSample(path).get(5, TimeUnit.SECONDS);
        assertNotNull(sample1);
        assertEquals(123, sample1.value().integerValue());
        InstantAssertions.assertInstantClose(now, sample1.timestamp(), Duration.ofMillis(1));

        // Check value on client
        Sample sample2 = connectedRemote.currentSample(path).join();
        assertNotNull(sample2);
        assertEquals(123, sample2.value().integerValue());
        InstantAssertions.assertInstantClose(now, sample2.timestamp(), Duration.ofMillis(1));

        // Check counters again
        {
            long sent = waitUntilChanged(0, connection.one::getSentMessages);
            assertEquals(1, sent);
            long received = waitUntilChanged(0, connection.one::getReceivedMessages);
            assertEquals(1, received);
            sent = waitUntilChanged(0, connection.two::getSentMessages);
            assertEquals(1, sent);
            received = waitUntilChanged(0, connection.two::getReceivedMessages);
            assertEquals(1, received);
            connection.resetCounters();
        }

        // Delete sample from client side
        connectedRemote.delete(path, null, null, 0l).get(5, TimeUnit.SECONDS);
        assertTrue(serverStorage.waitForDelete());
        serverStorage.resetWaiting();

        // Check counters after deletion
        {
            long sent = waitUntilChanged(0, connection.one::getSentMessages);
            assertEquals(1, sent);
            long received = waitUntilChanged(0, connection.two::getReceivedMessages);
            assertEquals(1, received);
            connection.resetCounters();
        }

        // Check that no value is present on server
        List<Sample> allClientSamples = connectedClient.samples(path).get(5, TimeUnit.SECONDS);
        assertTrue(allClientSamples.isEmpty());

        // Check that no value is present from client
        List<Sample> allRemoteSamples = connectedRemote.samples(path).get(5, TimeUnit.SECONDS);
        assertTrue(allRemoteSamples.isEmpty());

        // Final counters
        {
            long sent = waitUntilChanged(0, connection.one::getSentMessages);
            assertEquals(1, sent);
            long received = waitUntilChanged(0, connection.one::getReceivedMessages);
            assertEquals(1, received);
            sent = waitUntilChanged(0, connection.two::getSentMessages);
            assertEquals(1, sent);
            received = waitUntilChanged(0, connection.two::getReceivedMessages);
            assertEquals(1, received);
            connection.resetCounters();
        }
    }

    @Test
    void testByteStream() throws Exception {

        // Create bidirectional stream
        BidirectionalStream connection = new BidirectionalStream();

        // Remote side
        TestStorage remoteTestStorage = new TestStorage();
        ObservingStorage remoteStorage = new ObservingStorage(remoteTestStorage);

        var connectionToLocal = connection.one
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        HostedObservableStorage remoteConnectionToLocal = new HostedObservableStorage(remoteStorage, connectionToLocal);

        assertEquals(0, remoteConnectionToLocal.numberOfSubscriptions());

        // Local side
        TestStorage localStorage = new TestStorage();

        var connectionToRemote = connection.two
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        RemoteObservableStorage localConnectionToRemote = new RemoteObservableStorage(connectionToRemote);

        Subscription subscription = localConnectionToRemote.subscribe(localStorage);

        // Subscribe to the target path
        Path path = new Path("a", "b");
        Instant now = Instant.now();

        subscription.include(path, 0l).join();

        // Verify byte counts for subscription message
        {
            int messageLength = "{\"type\":\"include\",\"path\":[\"a\",\"b\"],\"depth\":0,\"id\":1}"
                .getBytes(StandardCharsets.UTF_8).length;

            long rCount = waitUntilChanged(0, connection.one::getReceivedBytes);
            assertEquals(messageLength + 4, rCount);
            long sCount = waitUntilChanged(0, connection.two::getSentBytes);
            assertEquals(messageLength + 4, sCount);

            assertEquals(0, connection.one.getSentBytes());
            assertEquals(0, connection.two.getReceivedBytes());
            connection.resetCounters();
        }

        assertEquals(1, waitUntilChanged(0, remoteConnectionToLocal::numberOfSubscriptions));

        // Send data to remote, wait until written
        localConnectionToRemote.receive(new Value.IntegerValue(123), path, now).join();
        assertTrue(remoteTestStorage.waitForWrite());

        // Verify echoed subscription bytes
        {
            int messageLength = "{\"path\":[\"a\",\"b\"],\"valueType\": \"integer\", \"value\": 123,\"time\":792080931}]}"
                .getBytes(StandardCharsets.UTF_8).length + 4;

            long r1 = waitUntilChanged(0, connection.one::getReceivedBytes);
            long s1 = waitUntilChanged(0, connection.one::getSentBytes);
            long r2 = waitUntilChanged(0, connection.two::getReceivedBytes);
            long s2 = waitUntilChanged(0, connection.two::getSentBytes);

            assertTrue(r1 >= messageLength);
            assertTrue(r1 <= messageLength + 9);
            assertTrue(r2 >= messageLength);
            assertTrue(r2 <= messageLength + 9);

            assertEquals(r1, s2);
            assertEquals(r2, s1);

            connection.resetCounters();
        }

        // Ensure that echoed messages are stored
        assertTrue(localStorage.waitForWrite());

        // Verify value exists locally (echoed back)
        {
            Sample sample = localStorage.currentSample(path).join();
            assertNotNull(sample);
            assertEquals(Value.of(123), sample.value());
            InstantAssertions.assertInstantClose(now, sample.timestamp(), Duration.ofMillis(1));
        }
    }
}
