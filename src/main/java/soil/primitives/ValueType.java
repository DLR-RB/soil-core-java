package soil.primitives;

/**
 * An enum indicating the primitive value types
 */
public enum ValueType {

    /** The absence of a value, represented as null */
    NULL(0),

    /** Unspecified binary data, represented as byte[] */
    DATA(1),

    /** A natural number, represented as int */
    INTEGER(2),

    /** A decimal value, represented as double */
    DOUBLE(3),

    /** A textual value, represented as String */
    STRING(4),

    /** A path value, represented as Path (containing List<String>) */
    PATH(5);

    private final int value;

    ValueType(int value) {
        this.value = value;
    }

    /**
     * Get the integer associated with this ValueType
     */
    public int getValue() {
        return value;
    }

    /**
     * Convert an int to a ValueType
     */
    public static ValueType fromInt(int value) {
        for (ValueType type : ValueType.values()) {
            if (type.value == value) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown ValueType: " + value);
    }
}
