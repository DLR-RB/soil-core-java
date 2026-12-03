package de.dlr.soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import de.dlr.soil.data.ValueType;
import de.dlr.soil.encoding.DecodingException;
import de.dlr.soil.messaging.MessageType;

/**
 * Defines the field names and the representation of message and value types of a JSON variant.
 */
interface JsonKeyConverter {

    /**
     * The keys to use for the individual fields
     * @return The keys to use
     */
    JsonKeys keys();

    /**
     * Write a message type
     * @param type The type to write
     * @param encoder The encoder to write to
     */
    void encodeMessageType(MessageType type, JsonEncoder encoder);

    /**
     * Decode a message type.
     * @param node The JSON value of the message type field
     * @return The decoded message type
     * @throws DecodingException if the type is not known, or not represented correctly
     */
    @NotNull MessageType decodeMessageType(@NotNull JsonNode node) throws DecodingException;

    /**
     * Write a value type
     * @param type The type to write
     * @param encoder The encoder to write to
     */
    void encodeValueType(ValueType type, JsonEncoder encoder);

    /**
     * Decode a value type.
     * @param node The JSON value of the value type
     * @return The decoded value type
     * @throws DecodingException if the type is not known, or not represented correctly
     */
    @NotNull ValueType decodeValueType(@NotNull JsonNode node) throws DecodingException;
}
