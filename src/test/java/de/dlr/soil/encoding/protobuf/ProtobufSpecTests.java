package de.dlr.soil.encoding.protobuf;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Timestamp;
import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.Message;
import de.dlr.soil.messaging.MessageType;

/**
 * Tests derived from the protobuf encoding specification (Docs/Encodings/protobuf/Protobuf.md).
 */
class ProtobufSpecTests {

    private final ProtobufEncoding encoding = new ProtobufEncoding();

    private static byte[] hex(String text) {
        return HexFormat.of().parseHex(text.replace(" ", ""));
    }

    private static String hex(byte[] data) {
        return HexFormat.ofDelimiter(" ").withUpperCase().formatHex(data);
    }

    private Message roundTrip(Message message) {
        return encoding.decode(encoding.encode(message));
    }

    // MARK: Examples

    @Test
    void integerAtRoot() {
        Message message = Message.value(Value.of(42), Path.empty());
        assertEquals("42 04 42 02 10 54", hex(encoding.encode(message)));
        Message decoded = encoding.decode(hex("42 04 42 02 10 54"));
        assertEquals(Value.of(42), decoded.sample().value());
        assertNull(decoded.sample().timestamp());
    }

    @Test
    void timestampedDouble() {
        Instant time = Instant.ofEpochSecond(1700000000, 125_000_000);
        Message message = Message.value(Value.of(1.5), Path.of("a"), time, null, null);
        String expected = "12 01 61 42 14 42 12 09 00 00 08 40 FC 54 D9 41 19 00 00 00 00 00 00 F8 3F";
        assertEquals(expected, hex(encoding.encode(message)));
        Message decoded = encoding.decode(hex(expected));
        assertEquals(Path.of("a"), decoded.path());
        assertEquals(time, decoded.sample().timestamp());
        assertEquals(Value.of(1.5), decoded.sample().value());
    }

    @Test
    void children() {
        SampleTree tree = new SampleTree();
        tree.addChild("a", Value.of(1));
        tree.addChild("b", Value.nullValue());
        Message message = Message.tree(tree, Path.empty());
        String expected = "42 16 4A 09 0A 01 61 12 04 42 02 10 02 4A 09 0A 01 62 12 04 42 02 48 00";
        assertEquals(expected, hex(encoding.encode(message)));
        Message decoded = encoding.decode(hex(expected));
        assertEquals(Value.of(1), decoded.children().get("a").samples().getFirst().value());
        assertEquals(Value.nullValue(), decoded.children().get("b").samples().getFirst().value());
    }

    @Test
    void request() {
        Message message = Message.request(Path.of("sensor"), null, null, null, 2L, 7L);
        assertEquals("08 01 12 06 73 65 6E 73 6F 72 30 02 38 07", hex(encoding.encode(message)));
        Message decoded = encoding.decode(hex("08 01 12 06 73 65 6E 73 6F 72 30 02 38 07"));
        assertEquals(MessageType.REQUEST, decoded.type());
        assertEquals(2L, decoded.depth());
        assertEquals(7L, decoded.id());
        assertNull(decoded.count());
    }

    @Test
    void subscriptionToEverything() {
        Message message = Message.subscribe(Path.empty(), null);
        assertEquals("08 03", hex(encoding.encode(message)));
        Message decoded = encoding.decode(hex("08 03"));
        assertEquals(MessageType.SUBSCRIPTION_INCLUSION, decoded.type());
        assertNull(decoded.depth());
        assertTrue(decoded.path().getComponents().isEmpty());
    }

    // MARK: Tagged values

    private void checkTagged(Value value, String bytes) {
        assertEquals(bytes, hex(encoding.encodeValue(value)));
        assertEquals(value, encoding.decodeValue(hex(bytes)));
    }

    @Test
    void taggedValues() {
        checkTagged(Value.nullValue(), "48 00");
        checkTagged(Value.of(5), "10 0A");
        checkTagged(Value.of(1.5), "19 00 00 00 00 00 00 F8 3F");
        checkTagged(Value.of("x"), "22 01 78");
        checkTagged(Value.of(new byte[]{1, 2, 3}), "2A 03 01 02 03");
        checkTagged(Value.ofPath("a", "b"), "32 06 0A 01 61 0A 01 62");
        checkTagged(Value.of(List.of(Value.of(1), Value.of("x"))), "3A 09 0A 02 10 02 0A 03 22 01 78");
        checkTagged(Value.of(Map.of("a", Value.of(1))), "42 09 0A 07 0A 01 61 12 02 10 02");
    }

    // MARK: Value content

    private void checkContent(Value value, String bytes) {
        assertEquals(bytes, hex(encoding.encodeValueContent(value)));
        assertEquals(value, encoding.decodeValueContent(hex(bytes), value.getValueType()));
    }

    @Test
    void valueContent() {
        checkContent(Value.nullValue(), "");
        checkContent(Value.of(5), "0A");
        checkContent(Value.of(1.5), "00 00 00 00 00 00 F8 3F");
        checkContent(Value.of("x"), "78");
        checkContent(Value.of(new byte[]{1, 2, 3}), "01 02 03");
        checkContent(Value.ofPath("a", "b"), "0A 01 61 0A 01 62");
        checkContent(Value.of(List.of(Value.of(1), Value.of("x"))), "0A 02 10 02 0A 03 22 01 78");
        checkContent(Value.of(Map.of("a", Value.of(1))), "0A 07 0A 01 61 12 02 10 02");
    }

    @Test
    void valueContentRejectsTrailingData() {
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(hex("0A 0A"), ValueType.INTEGER));
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(hex("00"), ValueType.NULL));
        assertThrows(DecodingException.class,
                () -> encoding.decodeValueContent(hex("00 00 00 00 00 00 F8 3F 00"), ValueType.DOUBLE));
        assertThrows(DecodingException.class, () -> encoding.decodeValueContent(hex("00 00"), ValueType.DOUBLE));
    }

    // MARK: Round trips

    @Test
    void zeroAndEmptyValuesAreTransmitted() {
        checkTagged(Value.of(0), "10 00");
        checkTagged(Value.of(""), "22 00");
        checkTagged(Value.of(List.of()), "3A 00");
        checkTagged(Value.of(Map.of()), "42 00");
        checkTagged(Value.of(0.0), "19 00 00 00 00 00 00 00 00");
    }

    @Test
    void extremeIntegers() {
        for (long v : new long[]{Long.MIN_VALUE, Long.MAX_VALUE, -1, 1}) {
            assertEquals(Value.of(v), encoding.decodeValue(encoding.encodeValue(Value.of(v))));
        }
    }

    @Test
    void nonFiniteDoubles() {
        Value inf = encoding.decodeValue(encoding.encodeValue(Value.of(Double.NEGATIVE_INFINITY)));
        assertEquals(Double.NEGATIVE_INFINITY, inf.doubleValue());
        Value nan = encoding.decodeValue(encoding.encodeValue(Value.of(Double.NaN)));
        assertTrue(Double.isNaN(nan.doubleValue()));
    }

    @Test
    void nestedValuesRoundTrip() {
        Map<String, Value> map = new LinkedHashMap<>();
        map.put("n", Value.nullValue());
        map.put("l", Value.of(List.of(Value.nullValue(), Value.of(List.of(Value.of(1))), Value.of(Map.of()))));
        map.put("p", Value.ofPath("x", "y"));
        Value value = Value.of(map);
        assertEquals(value, encoding.decodeValue(encoding.encodeValue(value)));
    }

    @Test
    void messageRoundTrip() {
        Instant t1 = Timestamp.withPrecision(Instant.ofEpochSecond(1700000000, 123_456_000));
        Instant t2 = t1.plusSeconds(5);
        SampleTree tree = new SampleTree(List.of(new Sample(Value.of("a"), t1), new Sample(Value.of(2), t2),
                new Sample(Value.nullValue())));
        tree.addChild("é", Value.of(1.25), t1);
        Message message = new Message(MessageType.DATA, Path.of("x", "y"), tree, t1, 3L, 0L, t2, -5L);
        Message decoded = roundTrip(message);
        assertEquals(message.type(), decoded.type());
        assertEquals(message.path(), decoded.path());
        assertEquals(t1, decoded.time());
        assertEquals(t2, decoded.end());
        assertEquals(3L, decoded.count());
        assertEquals(0L, decoded.depth());
        assertEquals(-5L, decoded.id());
        assertEquals(tree.samples(), decoded.samples());
        assertEquals(t1, decoded.children().get("é").samples().getFirst().timestamp());
    }

    @Test
    void allMessageTypes() {
        for (MessageType type : MessageType.values()) {
            Message message = new Message(type, Path.of("a"), SampleTree.empty(), null, null, 1L, null, null);
            Message decoded = roundTrip(message);
            assertEquals(type, decoded.type());
            assertEquals(1L, decoded.depth());
        }
    }

    @Test
    void zeroDepthIsWritten() {
        Message message = new Message(MessageType.REQUEST, Path.empty(), SampleTree.empty(), null, null, 0L, null, null);
        assertEquals("08 01 30 00", hex(encoding.encode(message)));
    }

    @Test
    void negativeCountAndDepthAreWrittenAsZero() {
        Message message = new Message(MessageType.REQUEST, Path.empty(), SampleTree.empty(), null, -4L, -1L, null, null);
        Message decoded = roundTrip(message);
        assertEquals(0L, decoded.count());
        assertEquals(0L, decoded.depth());
    }

    @Test
    void negativeIdUsesTenBytes() {
        Message message = new Message(MessageType.REQUEST, Path.empty(), SampleTree.empty(), null, null, null, null, -1L);
        assertEquals("08 01 38 FF FF FF FF FF FF FF FF FF 01", hex(encoding.encode(message)));
        assertEquals(-1L, encoding.decode(encoding.encode(message)).id());
    }

    @Test
    void largeUnsignedValuesAreClamped() {
        Message decoded = encoding.decode(hex("08 01 28 FF FF FF FF FF FF FF FF FF 01"));
        assertEquals(Long.MAX_VALUE, decoded.count());
    }

    @Test
    void dataIsOnlyEncodedForDataMessages() {
        SampleTree tree = new SampleTree(Value.of(1));
        Message message = new Message(MessageType.REQUEST, Path.empty(), tree, null, null, null, null, null);
        assertEquals("08 01", hex(encoding.encode(message)));
        // And ignored when decoding
        Message decoded = encoding.decode(hex("08 01 42 04 42 02 10 54"));
        assertTrue(decoded.tree().isEmpty());
    }

    @Test
    void emptyChildrenAreKept() {
        SampleTree tree = new SampleTree();
        tree.children.put("a", new SampleTree());
        Message decoded = roundTrip(Message.tree(tree, Path.empty()));
        assertTrue(decoded.children().containsKey("a"));
    }

    // MARK: Decoding rules

    @Test
    void missingDataIsEmptyTree() {
        assertTrue(encoding.decode(new byte[0]).tree().isEmpty());
        assertEquals(MessageType.DATA, encoding.decode(new byte[0]).type());
    }

    @Test
    void unknownMessageTypeIsRejected() {
        assertThrows(DecodingException.class, () -> encoding.decode(hex("08 06")));
    }

    @Test
    void unknownFieldsAreIgnored() {
        Message decoded = encoding.decode(hex("08 01 50 05 62 02 AA BB 6D 00 00 00 00 12 01 61"));
        assertEquals(Path.of("a"), decoded.path());
        assertEquals(MessageType.REQUEST, decoded.type());
    }

    @Test
    void samplesWithoutValueAreRejected() {
        assertThrows(DecodingException.class, () -> encoding.decode(hex("42 02 42 00")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("42 0B 42 09 09 00 00 00 00 00 00 00 00")));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(new byte[0]));
        // A value with only an unknown field
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("50 01")));
        // A map entry without value
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("42 03 0A 01 61")));
    }

    @Test
    void duplicateFieldsUseTheLastOccurrence() {
        // Two integers in the same oneof
        assertEquals(Value.of(2), encoding.decodeValue(hex("10 02 10 04")));
        // An integer followed by a string
        assertEquals(Value.of("x"), encoding.decodeValue(hex("10 02 22 01 78")));
        // Scalar message fields
        assertEquals(9L, encoding.decode(hex("08 01 38 07 38 09")).id());
    }

    @Test
    void onlyTheLastOccurrenceOfAScalarIsChecked() {
        // An unknown message type, followed by REQUEST
        assertEquals(MessageType.REQUEST, encoding.decode(hex("08 06 08 01")).type());
        // A start time of NaN, followed by 1.0
        Message message = encoding.decode(hex("19 00 00 00 00 00 00 F8 7F 19 00 00 00 00 00 00 F0 3F"));
        assertEquals(Instant.ofEpochSecond(1), message.time());
        // An invalid null value, followed by a valid one
        assertEquals(Value.nullValue(), encoding.decodeValue(hex("48 01 48 00")));
    }

    @Test
    void repeatedDataIsMerged() {
        // Children "a" = 1 and "b" = 1, then data with the child "a" = 2
        Message message = encoding.decode(hex("42 16 4A 09 0A 01 61 12 04 42 02 10 02 4A 09 0A 01 62 12 04 42 02 10 02 "
                + "42 0B 4A 09 0A 01 61 12 04 42 02 10 04"));
        assertEquals(2, message.children().size());
        assertEquals(Value.of(2), message.children().get("a").samples().getFirst().value());
        assertEquals(Value.of(1), message.children().get("b").samples().getFirst().value());
    }

    @Test
    void repeatedTreeOfAChildEntryIsMerged() {
        // A single entry "a" with two trees, which have the children "x" and "y"
        Message message = encoding.decode(hex("42 1F 4A 1D 0A 01 61 12 0B 4A 09 0A 01 78 12 04 42 02 10 02 "
                + "12 0B 4A 09 0A 01 79 12 04 42 02 10 04"));
        assertEquals(2, message.children().get("a").children.size());
    }

    @Test
    void repeatedMessagesOfAValueAreMerged() {
        assertEquals(Value.of(List.of(Value.of(1), Value.of(2))),
                encoding.decodeValue(hex("3A 04 0A 02 10 02 3A 04 0A 02 10 04")));
        assertEquals(Value.ofPath("a", "b"), encoding.decodeValue(hex("32 03 0A 01 61 32 03 0A 01 62")));
        assertEquals(Value.of(Map.of("a", Value.of(1), "b", Value.of(2))),
                encoding.decodeValue(hex("42 09 0A 07 0A 01 61 12 02 10 02 42 09 0A 07 0A 01 62 12 02 10 04")));
        // Entries with the same key are replaced, not merged
        assertEquals(Value.of(Map.of("a", Value.of(2))),
                encoding.decodeValue(hex("42 09 0A 07 0A 01 61 12 02 10 02 42 09 0A 07 0A 01 61 12 02 10 04")));
        // A single entry with two values
        assertEquals(Value.of(Map.of("a", Value.of(List.of(Value.of(1), Value.of(2))))),
                encoding.decodeValue(hex("42 15 0A 13 0A 01 61 12 06 3A 04 0A 02 10 02 12 06 3A 04 0A 02 10 04")));
    }

    @Test
    void anotherMemberOfTheOneofReplacesAMessage() {
        // A list, an integer, and another list
        assertEquals(Value.of(List.of(Value.of(2))),
                encoding.decodeValue(hex("3A 04 0A 02 10 02 10 0A 3A 04 0A 02 10 04")));
    }

    @Test
    void replacedMessagesMustBeValid() {
        // A truncated list, replaced by an integer
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("3A 01 0A 10 00")));
    }

    @Test
    void repeatedMessagesMustBeCompleteOnTheirOwn() {
        // The concatenation would be a valid list, but neither of the two parts is
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("3A 01 0A 3A 03 02 10 02")));
    }

    @Test
    void duplicateKeysUseTheLastEntry() {
        Value map = encoding.decodeValue(hex("42 12 0A 07 0A 01 61 12 02 10 02 0A 07 0A 01 61 12 02 10 04"));
        assertEquals(Value.of(Map.of("a", Value.of(2))), map);

        Message tree = encoding.decode(hex("42 16 4A 09 0A 01 61 12 04 42 02 10 02 4A 09 0A 01 61 12 04 42 02 10 04"));
        assertEquals(1, tree.children().size());
        assertEquals(Value.of(2), tree.children().get("a").samples().getFirst().value());
    }

    @Test
    void equivalentNamesAreDuplicates() {
        // "é" as one code point (C3 A9), and as "e" followed by a combining accent (65 CC 81)
        Message tree = encoding.decode(hex("42 19 4A 0A 0A 02 C3 A9 12 04 42 02 10 02 4A 0B 0A 03 65 CC 81 12 04 42 02 10 04"));
        assertEquals(1, tree.children().size());
        assertEquals(Value.of(2), tree.children().get("é").samples().getFirst().value());
    }

    @Test
    void nonFiniteTimestampsAreRejected() {
        assertThrows(DecodingException.class, () -> encoding.decode(hex("19 00 00 00 00 00 00 F8 7F")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("19 00 00 00 00 00 00 F0 7F")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("19 00 00 00 00 00 00 F0 FF")));
    }

    @Test
    void timestampsOutOfRangeAreClamped() {
        Instant latest = Timestamp.withPrecision(Instant.MAX);
        // The largest doubles as start and end time
        Message message = encoding.decode(hex("19 FF FF FF FF FF FF EF FF 21 FF FF FF FF FF FF EF 7F"));
        assertEquals(Instant.MIN, message.time());
        assertEquals(latest, message.end());
        // The limits survive a round trip
        assertEquals(Instant.MIN, roundTrip(message).time());
        assertEquals(latest, roundTrip(message).end());
        // Two samples which are clamped to the same timestamp
        Message samples = encoding.decode(hex("42 1A 42 0B 09 FF FF FF FF FF FF EF 7F 10 02 "
                + "42 0B 09 00 00 00 00 00 00 F0 7E 10 04"));
        assertEquals(1, samples.samples().size());
        assertEquals(Value.of(2), samples.sample().value());
        assertEquals(latest, samples.sample().timestamp());
    }

    @Test
    void invalidUtf8IsRejected() {
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("22 01 FF")));
    }

    @Test
    void malformedDataIsRejected() {
        assertThrows(DecodingException.class, () -> encoding.decode(hex("12")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("12 05 61")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("08")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("19 00 00")));
        assertThrows(DecodingException.class, () -> encoding.decode(hex("08 FF FF FF FF FF FF FF FF FF FF 01")));
        // Field number 0
        assertThrows(DecodingException.class, () -> encoding.decode(hex("00 01")));
    }

    @Test
    void fieldsWithAnotherWireTypeAreIgnored() {
        // The type as bytes, the path as VarInt, and the start time as VarInt
        Message message = encoding.decode(hex("0A 01 01 10 05 12 01 61 18 01"));
        assertEquals(MessageType.DATA, message.type());
        assertEquals(Path.of("a"), message.path());
        assertNull(message.time());
        // The time of a sample as VarInt
        assertNull(encoding.decode(hex("42 06 42 04 08 05 10 02")).sample().timestamp());
        // A string and a path as VarInt don't replace the integer
        assertEquals(Value.of(1), encoding.decodeValue(hex("10 02 20 05 30 00")));
        // A value needs a field with the correct wire type
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("20 05")));
    }

    @Test
    void groupsAreIgnored() {
        // An unknown field and a known field, encoded as groups
        assertEquals(Value.of(1), encoding.decodeValue(hex("53 08 01 54 10 02")));
        assertEquals(Value.of(1), encoding.decodeValue(hex("13 14 10 02")));
        // Without end, with an end of another field, and an end without start
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("10 02 53")));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("10 02 53 5C")));
        assertThrows(DecodingException.class, () -> encoding.decodeValue(hex("10 02 54")));
    }

    @Test
    void excessiveNestingIsRejected() {
        Value value = Value.nullValue();
        for (int i = 0; i < 300; i++) {
            value = Value.of(List.of(value));
        }
        byte[] data = encoding.encodeValue(value);
        assertThrows(DecodingException.class, () -> encoding.decodeValue(data));
    }

    @Test
    void childrenAreSortedForDeterministicOutput() {
        SampleTree tree = new SampleTree();
        tree.addChild("b", Value.of(1));
        tree.addChild("a", Value.of(1));
        byte[] data = encoding.encode(Message.tree(tree, Path.empty()));
        assertTrue(hex(data).startsWith("42 16 4A 09 0A 01 61"));
    }
}
