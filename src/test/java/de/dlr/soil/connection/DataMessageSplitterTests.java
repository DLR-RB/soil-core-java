package de.dlr.soil.connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageReceiver;
import de.dlr.soil.utils.RecordingConnection;

class DataMessageSplitterTests {

    private static Message request(long id) {
        return Message.request(Path.of("a"), null, null, null, null, id);
    }

    @Test
    void messagesReceivedBeforeTheReceiverIsSetAreDeliveredInOrder() {
        RecordingConnection connection = new RecordingConnection();
        DataMessageSplitter splitter = new DataMessageSplitter(connection);

        // The remote sends while the layers of the connection are still attached
        connection.receive(request(1));
        connection.receive(request(2));

        List<Long> ids = Collections.synchronizedList(new ArrayList<>());
        splitter.setReceiver(new MessageReceiver() {
            @Override
            public @NotNull CompletableFuture<Void> accept(@NotNull Message message) {
                ids.add(message.id());
                return CompletableFuture.completedFuture(null);
            }
        }).join();
        connection.receive(request(3));

        assertEquals(List.of(1L, 2L, 3L), ids);
    }
}
