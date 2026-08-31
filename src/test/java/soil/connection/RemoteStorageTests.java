package soil.connection;

import org.junit.jupiter.api.Test;
import soil.data.Path;
import soil.data.SampleTree;
import soil.data.Value;
import soil.encoding.json.JsonEncoding;
import soil.messaging.MessageConnection;
import soil.storage.CurrentStateStorage;
import soil.utils.BidirectionalConnection;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;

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
}
