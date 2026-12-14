package de.dlr.soil.encoding.protobuf;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.MessageType;

/**
 * Field numbers, wire types and enum values of soil.proto.
 */
final class ProtobufConstants {

    private ProtobufConstants() { }

    // Wire types
    static final int WIRE_VARINT = 0;
    static final int WIRE_FIXED64 = 1;
    static final int WIRE_LEN = 2;
    static final int WIRE_START_GROUP = 3;
    static final int WIRE_END_GROUP = 4;
    static final int WIRE_FIXED32 = 5;

    // PbMessage
    static final int MSG_TYPE = 1;
    static final int MSG_PATH = 2;
    static final int MSG_START_TIME = 3;
    static final int MSG_END_TIME = 4;
    static final int MSG_COUNT = 5;
    static final int MSG_DEPTH = 6;
    static final int MSG_ID = 7;
    static final int MSG_DATA = 8;

    // PbTree
    static final int TREE_SAMPLES = 8;
    static final int TREE_CHILDREN = 9;

    // PbSample
    static final int SAMPLE_TIME = 1;

    // The value fields of PbSample and PbValue
    static final int VALUE_INTEGER = 2;
    static final int VALUE_DOUBLE = 3;
    static final int VALUE_STRING = 4;
    static final int VALUE_DATA = 5;
    static final int VALUE_PATH = 6;
    static final int VALUE_LIST = 7;
    static final int VALUE_MAP = 8;
    static final int VALUE_NULL = 9;

    // PbPath, PbList, PbMap
    static final int PATH_COMPONENTS = 1;
    static final int LIST_VALUES = 1;
    static final int MAP_VALUES = 1;

    // Map entries
    static final int ENTRY_KEY = 1;
    static final int ENTRY_VALUE = 2;

    /** The maximum nesting of trees, lists and maps accepted when decoding */
    static final int MAX_NESTING = 256;

    static int messageTypeNumber(@NotNull MessageType type) {
        return switch (type) {
            case DATA -> 0;
            case REQUEST -> 1;
            case DELETION_REQUEST -> 2;
            case SUBSCRIPTION_INCLUSION -> 3;
            case SUBSCRIPTION_EXCLUSION -> 4;
            case SUBSCRIPTION_DELETION -> 5;
        };
    }

    static @NotNull MessageType messageType(long number) throws DecodingException {
        return switch ((int) Math.min(Math.max(number, -1), 1000)) {
            case 0 -> MessageType.DATA;
            case 1 -> MessageType.REQUEST;
            case 2 -> MessageType.DELETION_REQUEST;
            case 3 -> MessageType.SUBSCRIPTION_INCLUSION;
            case 4 -> MessageType.SUBSCRIPTION_EXCLUSION;
            case 5 -> MessageType.SUBSCRIPTION_DELETION;
            default -> throw new DecodingException("Unknown message type " + number);
        };
    }

    /**
     * The field number of the value field used for a SOIL type
     */
    static int valueField(@NotNull ValueType type) {
        return switch (type) {
            case NULL -> VALUE_NULL;
            case INTEGER -> VALUE_INTEGER;
            case DOUBLE -> VALUE_DOUBLE;
            case STRING -> VALUE_STRING;
            case DATA -> VALUE_DATA;
            case PATH -> VALUE_PATH;
            case LIST -> VALUE_LIST;
            case MAP -> VALUE_MAP;
        };
    }
}
