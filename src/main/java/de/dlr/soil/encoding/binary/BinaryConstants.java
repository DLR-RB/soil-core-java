package de.dlr.soil.encoding.binary;

import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.MessageType;

/**
 * Constants of the binary encoding.
 */
final class BinaryConstants {

    private BinaryConstants() { }

    static final int HAS_ID = 0x10;
    static final int HAS_COUNT = 0x08;
    static final int HAS_DEPTH = 0x04;
    static final int HAS_TIME = 0x02;
    static final int HAS_END = 0x01;

    static final int HAS_TIMESTAMP = 0x80;

    /** The maximum nesting depth of trees, lists and maps */
    static final int MAX_NESTING = 256;

    static int messageTypeCode(MessageType type) {
        return switch (type) {
            case DATA -> 0;
            case REQUEST -> 1;
            case DELETION_REQUEST -> 2;
            case SUBSCRIPTION_INCLUSION -> 3;
            case SUBSCRIPTION_EXCLUSION -> 4;
            case SUBSCRIPTION_DELETION -> 5;
        };
    }

    static MessageType messageType(int code) throws DecodingException {
        return switch (code) {
            case 0 -> MessageType.DATA;
            case 1 -> MessageType.REQUEST;
            case 2 -> MessageType.DELETION_REQUEST;
            case 3 -> MessageType.SUBSCRIPTION_INCLUSION;
            case 4 -> MessageType.SUBSCRIPTION_EXCLUSION;
            case 5 -> MessageType.SUBSCRIPTION_DELETION;
            default -> throw new DecodingException("Unknown message type " + code);
        };
    }

    static int valueTypeCode(ValueType type) {
        return switch (type) {
            case NULL -> 0;
            case INTEGER -> 1;
            case DOUBLE -> 2;
            case STRING -> 3;
            case DATA -> 4;
            case PATH -> 5;
            case LIST -> 6;
            case MAP -> 7;
        };
    }

    static ValueType valueType(int code) throws DecodingException {
        return switch (code) {
            case 0 -> ValueType.NULL;
            case 1 -> ValueType.INTEGER;
            case 2 -> ValueType.DOUBLE;
            case 3 -> ValueType.STRING;
            case 4 -> ValueType.DATA;
            case 5 -> ValueType.PATH;
            case 6 -> ValueType.LIST;
            case 7 -> ValueType.MAP;
            default -> throw new DecodingException("Unknown value type " + code);
        };
    }
}
