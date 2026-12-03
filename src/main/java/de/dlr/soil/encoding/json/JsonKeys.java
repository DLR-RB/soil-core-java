package de.dlr.soil.encoding.json;

import java.util.HashMap;
import java.util.Map;


/**
 *
 * @param MESSAGE_TYPE The key used for the top-level message type
 * @param PATH The key used for the top-level path
 * @param VALUE The key used for top-level and sample values
 * @param VALUE_TYPE The key used to indicate the data type of 'VALUE', at the top level and in samples
 * @param TIME The key used for top-level (start) time and sample time
 * @param SAMPLES The key used for sample containers
 * @param COUNT The key used for top-level count
 * @param DEPTH The key used for top-level depth
 * @param END The key used for top-level end time
 * @param ID The key used for top-level ids
 * @param CHILDREN The key used for child containers
 */
record JsonKeys(
        String MESSAGE_TYPE,
        String PATH,
        String VALUE,
        String VALUE_TYPE,
        String TIME,
        String SAMPLES,
        String COUNT,
        String DEPTH,
        String END,
        String ID,
        String CHILDREN
) {

    /**
     * A map of the string keys to JSON fields for lookups
     *
     * @return A map to JSON fields
     */
    Map<String, JsonKey> map() {
        Map<String, JsonKey> keys = new HashMap<>();
        keys.put(MESSAGE_TYPE, JsonKey.MESSAGE_TYPE);
        keys.put(PATH, JsonKey.PATH);
        keys.put(VALUE, JsonKey.VALUE);
        keys.put(VALUE_TYPE, JsonKey.VALUE_TYPE);
        keys.put(TIME, JsonKey.TIME);
        keys.put(SAMPLES, JsonKey.SAMPLES);
        keys.put(COUNT, JsonKey.COUNT);
        keys.put(DEPTH, JsonKey.DEPTH);
        keys.put(END, JsonKey.END);
        keys.put(ID, JsonKey.ID);
        keys.put(CHILDREN, JsonKey.CHILDREN);
        return keys;
    }
}
