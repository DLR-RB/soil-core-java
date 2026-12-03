package de.dlr.soil.nodes;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import de.dlr.soil.components.ObservableStorage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Value;
import de.dlr.soil.nodes.storage.StorageNode;
import de.dlr.soil.nodes.storage.typed.DataStorageNode;
import de.dlr.soil.nodes.storage.typed.DoubleStorageNode;
import de.dlr.soil.nodes.storage.typed.IntStorageNode;
import de.dlr.soil.nodes.storage.typed.PathStorageNode;
import de.dlr.soil.nodes.storage.typed.StringStorageNode;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.storage.ObservingStorage;


public class NodeTests {

    private ObservableStorage storage;

    private InMemoryStorage inMemoryStorage;

    @BeforeEach
    public void setup() {
        inMemoryStorage = new InMemoryStorage();
        storage = new ObservingStorage(inMemoryStorage);
    }

    @AfterEach
    public void teardown() {
        storage = null;
        inMemoryStorage.shutdown();
        inMemoryStorage = null;
    }

    @Test
    public void testIntegerValueSetGet() {
        IntStorageNode node = storage.intNode("intNode");
        Value.IntegerValue value = new Value.IntegerValue(123);

        node.set(value).join();
        Long result = node.get().join();

        assertNotNull(result);
        assertEquals(123, result.longValue());
    }

    @Test
    public void testDoubleValueSetGet() {
        DoubleStorageNode node = storage.doubleNode("doubleNode");
        Value.DoubleValue value = new Value.DoubleValue(3.14);

        node.set(value).join();
        Double result = node.get().join();
        assertNotNull(result);
        assertEquals(3.14, result.doubleValue());
    }

    @Test
    public void testStringValueSetGet() {
        StringStorageNode node = storage.stringNode("stringNode");
        Value.StringValue value = new Value.StringValue("hello");

        node.set(value).join();
        String result = node.get().join();

        assertEquals("hello", result);
    }

    @Test
    public void testDataValueSetGet() {
        DataStorageNode node = storage.dataNode("dataNode");
        byte[] data = new byte[]{1, 2, 3};
        Value.DataValue value = new Value.DataValue(data);

        node.set(value).join();
        byte[] result = node.get().join();

        assertArrayEquals(data, result);
    }

    @Test
    public void testPathValueSetGet() {
        PathStorageNode node = storage.pathNode("pathNode");
        Path p = Path.of("a", "b", "c");
        Value.PathValue value = new Value.PathValue(p);

        node.set(value).join();
        Path result = node.get().join();

        assertEquals(p, result);
    }

    @Test
    public void testNullValueSetGet() {
        StorageNode node = storage.at("nullNode");
        Value.NullValue value = new Value.NullValue();

        node.set(value).join();
        Value result = node.currentValue().join();

        assertNotNull(result);
    }

    @Test
    public void testTypedStorageChildren() {
        IntStorageNode parent = storage.intNode("parent");
        Value.IntegerValue parentValue = new Value.IntegerValue(10);
        parent.set(parentValue).join();

        StringStorageNode child = parent.stringChild("child");
        Value.StringValue childValue = new Value.StringValue("childValue");
        child.set(childValue).join();

        assertEquals(10, parent.get().join());
        assertEquals("childValue", child.get().join());
    }

    @Test
    public void testDeleteHistoryKeepsChildren() {
        StorageNode parent = storage.at(Path.of("parent"));
        IntStorageNode own = storage.intNode("parent");
        IntStorageNode child = parent.intChild("child");
        own.set(1).join();
        child.set(2).join();

        parent.deleteHistory().join();
        assertNull(own.get().join());
        assertEquals(2L, child.get().join());

        own.set(3).join();
        parent.deleteTree().join();
        assertNull(own.get().join());
        assertNull(child.get().join());
    }

    @Test
    public void testTypedGetWithOtherTypeIsNull() {
        storage.stringNode("mixed").set("text").join();
        assertNull(storage.intNode("mixed").get().join());
        assertNull(storage.doubleNode("mixed").get().join());
        assertEquals("text", storage.stringNode("mixed").get().join());
    }

    @Test
    public void testTypedGetReturnsNewestValue() {
        IntStorageNode node = storage.intNode("history");
        node.set(1, java.time.Instant.ofEpochSecond(20)).join();
        node.set(2, java.time.Instant.ofEpochSecond(10)).join();
        assertEquals(1L, node.get().join());
    }
}
