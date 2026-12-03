package de.dlr.soil.framing;

/**
 * Thrown when a message can't be framed, e.g. because it exceeds the maximum payload length.
 */
public class FramingException extends IllegalArgumentException {

    /**
     * Create a framing error
     * @param message The description of the error
     */
    public FramingException(String message) {
        super(message);
    }
}
