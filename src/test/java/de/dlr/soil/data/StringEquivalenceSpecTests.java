package de.dlr.soil.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.binary.BinaryEncoding;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.storage.InMemoryStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Strings of path components, child names and map keys that are equivalent according to
 * Unicode canonical equivalence are treated as equal, as specified in Model.md ("Strings and names").
 * Empty path components are allowed.
 */
class StringEquivalenceSpecTests {

    /** "é" as a single code point */
    private static final String PRECOMPOSED = "café";

    /** "é" as "e" followed by a combining acute accent */
    private static final String DECOMPOSED = "café";

    static Stream<MessageEncoding> encodings() {
        return Stream.of(new JsonEncoding(), new CompactJsonEncoding(), new BinaryEncoding());
    }

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    // MARK: Paths

    @Test
    void pathsWithEquivalentComponentsAreEqual() {
        assertNotEquals(PRECOMPOSED, DECOMPOSED);
        assertEquals(Path.of("a", PRECOMPOSED), Path.of("a", DECOMPOSED));
        assertEquals(Path.of("a", PRECOMPOSED).hashCode(), Path.of("a", DECOMPOSED).hashCode());
        assertEquals(0, Path.of("a", PRECOMPOSED).compareTo(Path.of("a", DECOMPOSED)));
    }

    @Test
    void pathsWithEquivalentComponentsHaveTheSamePrefix() {
        assertTrue(Path.of(PRECOMPOSED, "x").hasPrefix(Path.of(DECOMPOSED)));
        assertEquals(Path.of("x"), Path.of(PRECOMPOSED, "x").removingPrefix(Path.of(DECOMPOSED)));
    }

    @Test
    void stringsThatAreNotCanonicallyEquivalentAreDifferent() {
        // Only canonical equivalence applies, not compatibility equivalence or case folding
        assertNotEquals(Path.of("ﬁ"), Path.of("fi"));
        assertNotEquals(Path.of("e"), Path.of("E"));
        assertNotEquals(Path.of("é"), Path.of("e"));
        assertNotEquals(Path.of("a", "b"), Path.of("a/b"));
    }

    // MARK: Trees

    @Test
    void childLookupUsesEquivalence() {
        SampleTree tree = new SampleTree();
        tree.addChild(PRECOMPOSED, Value.of(1), t(10));
        assertNotNull(tree.getChild(DECOMPOSED));
        assertNotNull(tree.existingTree(Path.of(DECOMPOSED)));
    }

    @Test
    void storageUsesOneNodeForEquivalentNames() {
        InMemoryStorage storage = new InMemoryStorage();
        storage.accept(new Sample(Value.of(1), t(10)), Path.of("a", PRECOMPOSED)).join();
        storage.accept(new Sample(Value.of(2), t(20)), Path.of("a", DECOMPOSED)).join();

        SampleTree tree = storage.tree(Path.of("a"), null, null, null, null).join();
        assertEquals(1, tree.children.size());
        assertEquals(2, storage.tree(Path.of("a", PRECOMPOSED), null, null, 0L, null).join().samples().size());
        assertEquals(2, storage.tree(Path.of("a", DECOMPOSED), null, null, 0L, null).join().samples().size());
        storage.shutdown();
    }

    // MARK: Decoding

    @ParameterizedTest
    @MethodSource("encodings")
    void decodedChildNamesAreMergedIfEquivalent(MessageEncoding encoding) throws IOException {
        Map<String, SampleTree> children = new LinkedHashMap<>();
        children.put(PRECOMPOSED, new SampleTree(Value.of(1), t(10)));
        children.put(DECOMPOSED, new SampleTree(Value.of(2), t(20)));
        Message message = Message.tree(new SampleTree(children), Path.of());

        Message decoded = encoding.decode(encoding.encode(message));
        assertEquals(1, decoded.tree().children.size(), "Equivalent child names are duplicates");
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void decodedMapKeysAreMergedIfEquivalent(MessageEncoding encoding) throws IOException {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put(PRECOMPOSED, Value.of(1));
        map.put(DECOMPOSED, Value.of(2));
        Message message = Message.value(Value.of(map), Path.of());

        Message decoded = encoding.decode(encoding.encode(message));
        Map<String, Value> result = decoded.sample().value().mapValue();
        assertNotNull(result);
        assertEquals(1, result.size(), "Equivalent map keys are duplicates");
    }

    @Test
    void lastOfEquivalentJsonChildNamesWins() throws IOException {
        String json = "{\"children\":{\"" + PRECOMPOSED + "\":{\"value\":1,\"type\":\"integer\"},"
                + "\"" + DECOMPOSED + "\":{\"value\":2,\"type\":\"integer\"}}}";
        Message decoded = new JsonEncoding().decode(json.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, decoded.tree().children.size());
        assertEquals(Value.of(2), decoded.tree().getChild(PRECOMPOSED).newestValue());
    }

    @Test
    void lastOfEquivalentJsonMapKeysWins() throws IOException {
        String json = "{\"type\":\"map\",\"value\":[\"" + PRECOMPOSED + "\",\"integer\",1,\""
                + DECOMPOSED + "\",\"integer\",2]}";
        Message decoded = new JsonEncoding().decode(json.getBytes(StandardCharsets.UTF_8));
        Map<String, Value> map = decoded.sample().value().mapValue();
        assertNotNull(map);
        assertEquals(1, map.size());
        assertEquals(Value.of(2), map.values().iterator().next());
    }

    // MARK: Empty components

    @ParameterizedTest
    @MethodSource("encodings")
    void emptyPathComponentsSurviveEncoding(MessageEncoding encoding) throws IOException {
        Path path = Path.of("a", "", "b");
        Message message = Message.value(Value.of(1), path);
        assertEquals(path, encoding.decode(encoding.encode(message)).path());

        SampleTree tree = new SampleTree();
        tree.addChild("", Value.of(2), t(10));
        Message decoded = encoding.decode(encoding.encode(Message.tree(tree, Path.of())));
        assertNotNull(decoded.tree().getChild(""));
    }

    @Test
    void storageAcceptsEmptyPathComponents() {
        InMemoryStorage storage = new InMemoryStorage();
        Path path = Path.of("a", "", "b");
        storage.accept(new Sample(Value.of(1), t(10)), path).join();
        assertEquals(1, storage.tree(path, null, null, 0L, null).join().samples().size());
        assertNotEquals(Path.of("a", "b"), path);
        storage.shutdown();
    }
}
