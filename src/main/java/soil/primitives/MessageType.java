package soil.primitives;

/**
 * The type of a message used to exchange data between components.
 */
public enum MessageType {

    /** A message containing one or more samples */
    DATA(0),

    /** A request to receive data */
    REQUEST(1),

    /** A request to delete data */
    DELETION_REQUEST(2),

    /** A request to include a path in a subscription */
    SUBSCRIPTION_INCLUSION(3),

    /** A request to exclude a path in a subscription */
    SUBSCRIPTION_EXCLUSION(4),

    /** A request to delete a subscription */
    SUBSCRIPTION_DELETION(5);

    private final int code;

    MessageType(int code) {
        this.code = code;
    }

    /**
     * Returns the integer code associated with this message type.
     */
    public int getCode() {
        return code;
    }

    /**
     * Converts an integer code to the corresponding MessageType.
     *
     * @param code the integer code
     * @return the corresponding MessageType
     * @throws IllegalArgumentException if the code is invalid
     */
    public static MessageType fromCode(int code) {
        for (MessageType type : values()) {
            if (type.code == code) return type;
        }
        throw new IllegalArgumentException("Invalid MessageType code: " + code);
    }
}
