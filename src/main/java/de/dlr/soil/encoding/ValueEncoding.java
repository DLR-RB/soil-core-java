package de.dlr.soil.encoding;

import org.jetbrains.annotations.NotNull;

import de.dlr.soil.data.Value;
import de.dlr.soil.data.ValueType;

/**
 * An interface to encode single values independently of messages,
 * e.g. to store them in files or databases.
 * <br>
 * Two variants exist (see the "Value encodings" section of the encoding specification):
 * <ul>
 *     <li>Tagged values contain the type of the value, and are self-describing</li>
 *     <li>Value content contains only the content, and the type must be provided when decoding</li>
 * </ul>
 */
public interface ValueEncoding {

    /**
     * Encode a value together with its type.
     * @param value The value to encode
     * @return The encoded data
     */
    byte @NotNull [] encodeValue(@NotNull Value value);

    /**
     * Decode a tagged value.
     * @param data The encoded data, containing the type and the content of the value
     * @return The decoded value
     * @throws DecodingException if the data is not a valid tagged value, or contains additional data
     */
    @NotNull Value decodeValue(byte @NotNull [] data) throws DecodingException;

    /**
     * Encode only the content of a value, without its type.
     * @param value The value to encode
     * @return The encoded content
     */
    byte @NotNull [] encodeValueContent(@NotNull Value value);

    /**
     * Decode the content of a value with a known type.
     * @param data The encoded content of the value
     * @param type The type of the value
     * @return The decoded value, always of the given type
     * @throws DecodingException if the data is not a valid value of the type, or contains additional data
     */
    @NotNull Value decodeValueContent(byte @NotNull [] data, @NotNull ValueType type) throws DecodingException;
}
