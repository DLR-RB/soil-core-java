package de.dlr.soil.encoding;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.binary.BinaryEncoding;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests derived from the binary encoding specification (Docs/Encodings/Binary.md).
 */
class BinarySpecTests {

    private final BinaryEncoding encoding = new BinaryEncoding();

    @Test
    void timestampsOutOfRangeAreClamped() {
        // A request with a start time of -1e300 and an end time of 1e300
        Message message = encoding.decode(HexFormat.of().parseHex("23FE37E43C8800759C7E37E43C8800759C00"));
        assertEquals(Instant.MIN, message.time());
        assertEquals(Timestamp.withPrecision(Instant.MAX), message.end());
    }

    private static byte[] hex(String text) {
        return HexFormat.of().parseHex(text.replace(" ", ""));
    }

    private static String hex(byte[] data) {
        return HexFormat.ofDelimiter(" ").withUpperCase().formatHex(data);
    }

    private void assertEncodes(String expectedHex, Message message) {
        assertEquals(expectedHex, hex(encoding.encode(message)));
    }

    private void assertRejected(String hexData) {
        assertThrows(DecodingException.class, () -> encoding.decode(hex(hexData)), hexData);
    }

    private Message roundTrip(Message message) {
        return encoding.decode(encoding.encode(message));
    }

    // MARK: Examples

    @Test
    void integerAtRootPath() {
        Message message = Message.tree(new SampleTree(new Sample(Value.of(42))), Path.of());
        assertEncodes("00 00 01 01 54", message);
        Message decoded = encoding.decode(hex("00 00 01 01 54"));
        assertEquals(MessageType.DATA, decoded.type());
        assertEquals(Path.of(), decoded.path());
        assertEquals(Value.of(42), decoded.sample().value());
        assertNull(decoded.sample().timestamp());
    }

    @Test
    void doubleWithTimestamp() {
        String expected = "00 01 01 61 01 82 41 D9 54 FC 40 08 00 00 3F F8 00 00 00 00 00 00";
        Message message = Message.tree(new SampleTree(Value.of(1.5), Timestamp.fromUnix(1700000000.125)), Path.of("a"));
        assertEncodes(expected, message);
        Message decoded = encoding.decode(hex(expected));
        assertEquals(Path.of("a"), decoded.path());
        assertEquals(Value.of(1.5), decoded.sample().value());
        assertEquals(Timestamp.fromUnix(1700000000.125), decoded.sample().timestamp());
    }

    @Test
    void twoChildren() {
        String expected = "00 00 20 01 61 01 01 02 01 62 01 00";
        Map<String, SampleTree> children = new LinkedHashMap<>();
        // Children are sorted by name when encoding, independent of the order in the tree
        children.put("b", new SampleTree(new Sample(Value.nullValue())));
        children.put("a", new SampleTree(new Sample(Value.of(1))));
        assertEncodes(expected, Message.tree(new SampleTree(children), Path.of()));
        Message decoded = encoding.decode(hex(expected));
        assertEquals(Value.of(1), decoded.tree().getChild("a").newestValue());
        assertEquals(Value.nullValue(), decoded.tree().getChild("b").newestValue());
    }

    @Test
    void requestMessage() {
        String expected = "34 07 02 01 06 73 65 6E 73 6F 72";
        Message request = Message.request(Path.of("sensor"), null, null, null, 2L, 7L);
        assertEncodes(expected, request);
        Message decoded = encoding.decode(hex(expected));
        assertEquals(MessageType.REQUEST, decoded.type());
        assertEquals(7L, decoded.id());
        assertEquals(2L, decoded.depth());
        assertEquals(Path.of("sensor"), decoded.path());
        assertNull(decoded.count());
        assertNull(decoded.time());
        assertNull(decoded.end());
    }

    @Test
    void subscriptionToAllData() {
        assertEncodes("60 00", Message.subscribe(Path.of(), null));
        Message decoded = encoding.decode(hex("60 00"));
        assertEquals(MessageType.SUBSCRIPTION_INCLUSION, decoded.type());
        assertNull(decoded.depth());
    }

    @Test
    void emptyDataMessage() {
        assertEncodes("00 00 00", Message.tree(SampleTree.empty(), Path.of()));
    }

    // MARK: Header

    @Test
    void headerFlagsAndFieldOrder() {
        Message message = new Message(MessageType.DELETION_REQUEST, Path.of(), SampleTree.empty(),
                Timestamp.fromUnix(1.5), 3L, 4L, Timestamp.fromUnix(2.0), 5L);
        // 0x40 | 0x1F, then ID, COUNT, DEPTH, TIME, END, PATH
        assertEncodes("5F 05 03 04 3F F8 00 00 00 00 00 00 40 00 00 00 00 00 00 00 00", message);
        Message decoded = roundTrip(message);
        assertEquals(message, decoded);
    }

    @Test
    void allMessageTypes() {
        MessageType[] types = MessageType.values();
        for (MessageType type : types) {
            Message message = new Message(type, Path.of("x"), SampleTree.empty(), null, null, null, null, null);
            assertEquals(type, roundTrip(message).type());
        }
        assertRejected("C0 00");
        assertRejected("E0 00");
    }

    @Test
    void negativeIdUsesNineBytes() {
        Message message = new Message(MessageType.REQUEST, Path.of(), SampleTree.empty(), null, null, null, null, -1L);
        assertEncodes("30 FF FF FF FF FF FF FF FF FF 00", message);
        assertEquals(-1L, roundTrip(message).id());
        Message min = new Message(MessageType.REQUEST, Path.of(), SampleTree.empty(), null, null, null, null, Long.MIN_VALUE);
        assertEquals(Long.MIN_VALUE, roundTrip(min).id());
    }

    @Test
    void negativeCountAndDepthAreEncodedAsZero() {
        Message message = new Message(MessageType.REQUEST, Path.of(), SampleTree.empty(), null, -2L, -3L, null, null);
        assertEncodes("2C 00 00 00", message);
    }

    @Test
    void largeCountAndDepthAreClamped() {
        // 2^64 - 1 does not fit into a signed long
        String max = " FF".repeat(9);
        Message decoded = encoding.decode(hex("2C" + max + max + " 00"));
        assertEquals(Long.MAX_VALUE, decoded.count());
        assertEquals(Long.MAX_VALUE, decoded.depth());
    }

    @Test
    void dataFieldsOnlyInDataMessages() {
        // The tree is not encoded for other message types
        Message request = new Message(MessageType.REQUEST, Path.of(), new SampleTree(Value.of(1)), null, null, null, null, null);
        assertEncodes("20 00", request);
        // Message time of data messages is not a sample timestamp
        Message data = new Message(MessageType.DATA, Path.of(), new SampleTree(Value.of(1)), Timestamp.fromUnix(2.0), null, null, null, null);
        assertEncodes("02 40 00 00 00 00 00 00 00 00 01 01 02", data);
        Message decoded = roundTrip(data);
        assertEquals(Timestamp.fromUnix(2.0), decoded.time());
        assertNull(decoded.sample().timestamp());
    }

    // MARK: VarInt

    @Test
    void varIntExamples() {
        assertEquals("96 01", hex(varInt(150)));
        assertEquals("80 01", hex(varInt(128)));
        assertEquals("AC 02", hex(varInt(300)));
        assertEquals("FF FF FF FF FF FF FF 7F", hex(varInt((1L << 56) - 1)));
        assertEquals("80 80 80 80 80 80 80 80 01", hex(varInt(1L << 56)));
        assertEquals("FF FF FF FF FF FF FF FF FF", hex(varInt(-1L)));
    }

    /** Encode a VarInt through the length of a data value */
    private byte[] varInt(long value) {
        // Use the id field, which is encoded as a plain VarInt
        Message m = new Message(MessageType.REQUEST, Path.of(), SampleTree.empty(), null, null, null, null, value);
        byte[] encoded = encoding.encode(m);
        byte[] result = new byte[encoded.length - 2];
        System.arraycopy(encoded, 1, result, 0, result.length);
        return result;
    }

    @Test
    void nonMinimalVarIntIsAccepted() {
        // Path with count encoded as 80 00 (= 0)
        Message decoded = encoding.decode(hex("20 80 00"));
        assertEquals(Path.of(), decoded.path());
    }

    @Test
    void zigZagExamples() {
        assertEquals("00", hex(encoding.encodeValueContent(Value.of(0))));
        assertEquals("01", hex(encoding.encodeValueContent(Value.of(-1))));
        assertEquals("02", hex(encoding.encodeValueContent(Value.of(1))));
        assertEquals("03", hex(encoding.encodeValueContent(Value.of(-2))));
        assertEquals("F6 01", hex(encoding.encodeValueContent(Value.of(123))));
        assertEquals("FE FF FF FF FF FF FF FF FF", hex(encoding.encodeValueContent(Value.of(Long.MAX_VALUE))));
        assertEquals("FF FF FF FF FF FF FF FF FF", hex(encoding.encodeValueContent(Value.of(Long.MIN_VALUE))));
        assertEquals(Value.of(Long.MIN_VALUE), encoding.decodeValueContent(hex("FF FF FF FF FF FF FF FF FF"), ValueType.INTEGER));
    }

    // MARK: Values

    @Test
    void valueContentExamples() {
        assertEquals("", hex(encoding.encodeValueContent(Value.nullValue())));
        assertEquals("F6 01", hex(encoding.encodeValueContent(Value.of(123))));
        assertEquals("40 09 1E B8 51 EB 85 1F", hex(encoding.encodeValueContent(Value.of(3.14))));
        assertEquals("03 61 62 63", hex(encoding.encodeValueContent(Value.of("abc"))));
        assertEquals("02 AB BA", hex(encoding.encodeValueContent(Value.of(new byte[]{(byte) 0xAB, (byte) 0xBA}))));
        assertEquals("02 01 61 01 62", hex(encoding.encodeValueContent(Value.of(Path.of("a", "b")))));
        assertEquals("02 03 01 61 01 F6 01", hex(encoding.encodeValueContent(Value.of(List.of(Value.of("a"), Value.of(123))))));
        assertEquals("01 01 61 01 F6 01", hex(encoding.encodeValueContent(Value.of(Map.of("a", Value.of(123))))));
    }

    @Test
    void taggedValueExample() {
        assertEquals("01 F6 01", hex(encoding.encodeValue(Value.of(123))));
        assertEquals(Value.of(123), encoding.decodeValue(hex("01 F6 01")));
        assertEquals(Value.nullValue(), encoding.decodeValue(hex("00")));
        assertEquals(Value.nullValue(), encoding.decodeValueContent(new byte[0], ValueType.NULL));
    }

    @Test
    void valueEncodingRejectsTrailingAndTruncatedData() {
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("01 F6 01 00")));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("01 F6")));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(new byte[0]));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("08")));
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(hex("00"), ValueType.NULL));
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(hex("40 09 1E"), ValueType.DOUBLE));
    }

    @Test
    void mapEntriesAreSortedAndLastDuplicateWins() {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put("b", Value.of(2));
        map.put("a", Value.of(1));
        assertEquals("02 01 61 01 02 01 62 01 04", hex(encoding.encodeValueContent(Value.of(map))));
        Value decoded = encoding.decodeValueContent(hex("02 01 61 01 02 01 61 01 04"), ValueType.MAP);
        assertEquals(Value.of(Map.of("a", Value.of(2))), decoded);
    }

    @Test
    void allValueTypesRoundTrip() {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put("x", Value.of(List.of(Value.nullValue(), Value.of(Double.NaN))));
        map.put("ü", Value.of(Path.of()));
        List<Value> values = List.of(
                Value.nullValue(), Value.of(0), Value.of(Long.MAX_VALUE), Value.of(Long.MIN_VALUE),
                Value.of(-0.0), Value.of(Double.NaN), Value.of(Double.POSITIVE_INFINITY), Value.of(Double.NEGATIVE_INFINITY),
                Value.of(""), Value.of("Grüße 🌍"), Value.of(new byte[0]), Value.of(new byte[300]),
                Value.of(Path.of()), Value.of(Path.of("a", "", "c")),
                Value.of(List.of()), Value.of(map), Value.of(Map.of()));
        for (Value value : values) {
            assertEquals(value, encoding.decodeValue(encoding.encodeValue(value)), value.toString());
            assertEquals(value, encoding.decodeValueContent(encoding.encodeValueContent(value), value.getValueType()));
            Message message = Message.tree(new SampleTree(value, Timestamp.fromUnix(5)), Path.of("v"));
            assertEquals(message.tree(), roundTrip(message).tree(), value.toString());
        }
    }

    @Test
    void invalidUtf8IsReplaced() {
        // String of one invalid byte
        assertEquals(Value.of("�"), encoding.decodeValueContent(hex("01 FF"), ValueType.STRING));
    }

    // MARK: Trees

    @Test
    void extendedCounts() {
        List<Sample> samples = new ArrayList<>();
        Map<String, SampleTree> children = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) {
            samples.add(new Sample(Value.of(i), Instant.ofEpochSecond(i)));
            children.put("c" + (100 + i), new SampleTree(Value.of(i)));
        }
        SampleTree tree = new SampleTree(samples, children);
        byte[] encoded = encoding.encode(Message.tree(tree, Path.of()));
        // Header, path, tree header with both counts extended, then the extended counts
        assertEquals("00 00 FF 14 14", hex(java.util.Arrays.copyOfRange(encoded, 0, 5)));
        Message decoded = encoding.decode(encoded);
        assertEquals(tree, decoded.tree());

        // Exactly 15 uses the extended count
        SampleTree fifteen = new SampleTree(new ArrayList<>(samples.subList(0, 15)));
        byte[] encoded15 = encoding.encode(Message.tree(fifteen, Path.of()));
        assertEquals("00 00 0F 0F", hex(java.util.Arrays.copyOfRange(encoded15, 0, 4)));
        assertEquals(fifteen, encoding.decode(encoded15).tree());
    }

    @Test
    void sampleOrderIsPreserved() {
        SampleTree tree = new SampleTree(List.of(
                new Sample(Value.of(2), Instant.ofEpochSecond(20)),
                new Sample(Value.of(1), Instant.ofEpochSecond(10)),
                new Sample(Value.of(3))));
        assertEquals(tree.samples(), roundTrip(Message.tree(tree, Path.of())).samples());
    }

    @Test
    void duplicateChildNamesUseLastChild() {
        // Two children named "a": first 1, then 2
        Message decoded = encoding.decode(hex("00 00 20 01 61 01 01 02 01 61 01 01 04"));
        assertEquals(1, decoded.tree().children.size());
        assertEquals(Value.of(2), decoded.tree().getChild("a").newestValue());
    }

    // MARK: Decoding rules

    @ParameterizedTest
    @ValueSource(strings = {
            "",                     // No header
            "00",                   // Missing path
            "00 00",                // Missing tree
            "00 00 01",             // Missing sample
            "00 00 01 01",          // Missing value
            "00 00 01 01 54 00",    // Trailing data
            "20 00 00",             // Trailing data after request
            "00 00 01 08",          // Unknown value type
            "00 00 01 7F",          // Unknown value type
            "00 01 05 61",          // Path component longer than remaining data
            "00 05 01 61",          // More path components than remaining bytes
            "00 00 01 03 0A 61",    // String longer than remaining data
            "00 00 01 82 7F F0 00 00 00 00 00 00 00", // Non-finite timestamp
            "02 7F F8 00 00 00 00 00 00 00 00",       // NaN message time
            "30 FF FF",             // Truncated VarInt
            "00 00 F0",             // Extended child count missing
            "00 00 F0 64",          // Child count larger than remaining bytes
            "00 00 01 06 05 00",    // List count larger than remaining bytes
            "00 00 01 06 01 09",    // Unknown type in list
    })
    void invalidMessagesAreRejected(String hexData) {
        assertRejected(hexData);
    }

    @Test
    void deepNestingIsRejected() {
        // A tree with 10_000 nested children named "a"
        StringBuilder sb = new StringBuilder("00 00");
        for (int i = 0; i < 10_000; i++) {
            sb.append(" 10 01 61");
        }
        sb.append(" 00");
        assertRejected(sb.toString());

        // A list nested 10_000 times
        StringBuilder list = new StringBuilder("00 00 01 06");
        for (int i = 0; i < 10_000; i++) {
            list.append(" 01 06");
        }
        list.append(" 00");
        assertRejected(list.toString());
    }

    @Test
    void complexMessageRoundTrip() {
        SampleTree tree = new SampleTree(
                List.of(new Sample(Value.of("root"), Timestamp.fromUnix(1.25)), new Sample(Value.of(2.5))),
                Map.of("a", new SampleTree(Value.of(Path.of("x", "y")), Timestamp.fromUnix(-100.5),
                                Map.of("deep", new SampleTree(Value.of(new byte[]{1, 2, 3})))),
                        "b", new SampleTree(Value.of(List.of(Value.of(1), Value.of(Map.of("k", Value.nullValue())))))));
        Message message = new Message(MessageType.DATA, Path.of("p", "q"), tree,
                Timestamp.fromUnix(99.5), 4L, null, null, 12345L);
        assertEquals(message, roundTrip(message));
    }
}
