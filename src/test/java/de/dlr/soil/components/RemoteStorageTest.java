package de.dlr.soil.components;

import java.time.Duration;
import java.time.Instant;

import de.dlr.soil.connection.HostedObservableStorage;
import de.dlr.soil.connection.HostedStorage;
import de.dlr.soil.connection.RemoteObservableStorage;
import de.dlr.soil.connection.RemoteStorage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.framing.SyncByteLengthFraming;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.ObservingStorage;
import de.dlr.soil.utils.BidirectionalConnection;
import de.dlr.soil.utils.BidirectionalStream;
import de.dlr.soil.utils.InstantAssertions;
import de.dlr.soil.utils.TestStorage;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.nio.charset.StandardCharsets;

class RemoteStorageTest {

    private static <T> T waitUntilChanged(T initialValue, Supplier<T> supplier) throws InterruptedException {
        int tries = 10;
        while (tries > 0) {
            T current = supplier.get();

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

        connectedRemote.accept(Value.of(123), path, now).join();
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
        Sample sample1 = connectedClient.getStorage().currentSample(path).get(5, TimeUnit.SECONDS);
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
        connectedRemote.delete(path, null, null, 0L).get(5, TimeUnit.SECONDS);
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
        List<Sample> allClientSamples = connectedClient.getStorage().samples(path).get(5, TimeUnit.SECONDS);
        assertNotNull(allClientSamples);
        assertTrue(allClientSamples.isEmpty());

        // Check that no value is present from client
        List<Sample> allRemoteSamples = connectedRemote.samples(path).get(5, TimeUnit.SECONDS);
        assertNotNull(allRemoteSamples);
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

        connectedRemote.shutdown();
        serverStorage.shutdown();
    }

    @Test
    void testStorageWithObservationOverByteStream() throws Exception {

        // Create bidirectional stream
        BidirectionalStream connection = new BidirectionalStream();

        // Remote side
        TestStorage remoteTestStorage = new TestStorage();
        ObservingStorage remoteStorage = new ObservingStorage(remoteTestStorage);

        MessageConnection connectionToLocal = connection.one
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        HostedObservableStorage remoteConnectionToLocal = new HostedObservableStorage(remoteStorage, connectionToLocal);

        // Local side
        TestStorage localStorage = new TestStorage();

        MessageConnection connectionToRemote = connection.two
                        .apply(new SyncByteLengthFraming())
                        .apply(new JsonEncoding());

        RemoteObservableStorage localConnectionToRemote = new RemoteObservableStorage(connectionToRemote);
        localConnectionToRemote.setReceiver(localStorage).join();

        // Subscribe to the target path
        Path path = new Path("a", "b");
        Instant now = Instant.now();

        localConnectionToRemote.subscribe(path, 0L).join();
        assertTrue(localConnectionToRemote.isSubscribed(path));

        // Verify byte counts for subscription message
        {
            int messageLength = "{\"message\":\"include\",\"path\":[\"a\",\"b\"],\"depth\":0}"
                .getBytes(StandardCharsets.UTF_8).length;

            long rCount = waitUntilChanged(0, connection.one::getReceivedBytes);
            assertEquals(messageLength + 4, rCount);
            long sCount = waitUntilChanged(0, connection.two::getSentBytes);
            assertEquals(messageLength + 4, sCount);

            assertEquals(0, connection.one.getSentBytes());
            assertEquals(0, connection.two.getReceivedBytes());
            connection.resetCounters();
        }

        // Add data on the remote, expect it to be transmitted to the client
        waitUntilChanged(false, () -> {
            return remoteStorage.isSubscribed(path);
        });
        assertTrue(remoteStorage.isSubscribed(path));
        remoteStorage.accept(Value.of(123), path, now).join();
        assertTrue(remoteTestStorage.waitForWrite());

        // Verify the transmitted subscription bytes
        {
            int messageLength = "{\"path\":[\"a\",\"b\"],\"type\": \"integer\", \"value\": 123,\"time\":792080931}]}"
                .getBytes(StandardCharsets.UTF_8).length + 4;

            long sent = waitUntilChanged(0, connection.one::getSentBytes);
            assertNotEquals(0, sent);
            assertTrue(sent >= messageLength);
            assertTrue(sent <= messageLength + 9);

            long received = waitUntilChanged(0, connection.two::getReceivedBytes);
            assertNotEquals(0, received);
            assertTrue(received >= messageLength);
            assertTrue(received <= messageLength + 9);

            assertEquals(sent, received);
            connection.resetCounters();
        }

        // Ensure that the subscribed data is stored
        assertTrue(localStorage.waitForWrite());

        // Verify value exists locally
        {
            Sample sample = localStorage.currentSample(path).join();
            assertNotNull(sample);
            assertEquals(Value.of(123), sample.value());
            InstantAssertions.assertInstantClose(now, sample.timestamp(), Duration.ofMillis(1));
        }

        // Prevent unused variable
        remoteConnectionToLocal.getConnection().close();

        remoteTestStorage.shutdown();
        localStorage.shutdown();
    }
}
