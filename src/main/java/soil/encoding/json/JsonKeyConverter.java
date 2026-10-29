package soil.encoding.json;

import org.jetbrains.annotations.NotNull;
import soil.data.ValueType;
import soil.messaging.MessageType;


interface JsonKeyConverter {

    /**
     * The keys to use for the individual fields
     * @return The keys to use
     */
    JsonKeys keys();

    void encodeMessageType(MessageType type, JsonEncoder encoder);

    /**
     * Decode a message type from the decoders current position.
     * Assumes that a type is present in the representation of the converter
     * @param decoder The decoder to use to get the message type
     * @return The decoded message type
     * @throws IllegalArgumentException An error, if the raw type is not known, or if the JSON is invalid
     */
    @NotNull MessageType decodeMessageType(JsonDecoder decoder) throws IllegalArgumentException;

    void encodeValueType(ValueType type, JsonEncoder encoder);

    /**
     * Decode a value type from the decoders current position.
     * Assumes that a value is present in the representation of the converter
     * @param decoder The decoder to use to get the value type
     * @return The decoded value type
     * @throws IllegalArgumentException An error, if the raw value is not known, or if the JSON is invalid
     */
    @NotNull ValueType decodeValueType(JsonDecoder decoder) throws IllegalArgumentException;
}
