package de.dlr.soil.encoding;

/**
 * Thrown by encodings when binary data can't be decoded,
 * e.g. because it is malformed or doesn't follow the specification of the encoding.
 */
public class DecodingException extends IllegalArgumentException {

    /**
     * Create a decoding error
     * @param message The description of the error
     */
    public DecodingException(String message) {
        super(message);
    }

    /**
     * Create a decoding error caused by another exception
     * @param message The description of the error
     * @param cause The underlying error
     */
    public DecodingException(String message, Throwable cause) {
        super(message, cause);
    }
}
