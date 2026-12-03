package de.dlr.soil.connection;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.binary.BinaryEncoding;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.CurrentStateStorage;
import de.dlr.soil.utils.BidirectionalConnection;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;


public class RemoteStorageTests {

    @Test
    public void testRemoteStorage() throws ExecutionException, InterruptedException {
        CurrentStateStorage currentStateStorage = new CurrentStateStorage();
        currentStateStorage.accept(Value.of(123), Path.of("abc")).get();
        currentStateStorage.accept(Value.of(234), Path.of("abc", "b")).get();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection a = connection.one.apply(new JsonEncoding());
        HostedStorage hosted = new HostedStorage(currentStateStorage, a);

        MessageConnection b = connection.two.apply(new JsonEncoding());
        RemoteStorage remote = new RemoteStorage(b, Duration.ofSeconds(5));

        SampleTree tree = remote.tree(Path.of("abc"), Instant.now().plusMillis(1000), null).get();
        assertFalse(tree.isEmpty());
        assertEquals(1, tree.children.size());

        a.close();
        b.close();
        remote.shutdown();
    }

    static Stream<Supplier<MessageEncoding>> encodings() {
        return Stream.of(JsonEncoding::new, CompactJsonEncoding::new, BinaryEncoding::new);
    }

    @ParameterizedTest
    @MethodSource("encodings")
    public void requestsWorkWithAllEncodings(Supplier<MessageEncoding> encoding) {
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(Value.of(1), Path.of("a"), Instant.ofEpochSecond(10)).join();
        storage.accept(Value.of("x"), Path.of("a", "b"), Instant.ofEpochSecond(20)).join();

        BidirectionalConnection connection = new BidirectionalConnection();
        MessageConnection a = connection.one.apply(encoding.get());
        HostedStorage hosted = new HostedStorage(storage, a);
        MessageConnection b = connection.two.apply(encoding.get());
        RemoteStorage remote = new RemoteStorage(b, Duration.ofSeconds(5));

        SampleTree tree = remote.tree(Path.of("a"), null, null, null, null).join();
        assertEquals(Value.of(1), tree.newestValue());
        assertEquals(Value.of("x"), tree.getChild("b").newestValue());

        // Empty responses complete the request without waiting for the timeout
        long start = System.nanoTime();
        assertTrue(remote.tree(Path.of("missing"), null, null, null, null).join().isEmpty());
        assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(4)) < 0);

        a.close();
        b.close();
        remote.shutdown();
        storage.shutdown();
    }
}
