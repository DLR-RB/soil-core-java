package de.dlr.soil.encoding.json;

/**
 * The json fields used for the JSON encoding.
 */
public enum JsonKey {

    /** MESSAGE_TYPE The key used for the top-level message type */
    MESSAGE_TYPE,

    /** The key used for the top-level path */
    PATH,

    /** The key used for top-level and sample values */
    VALUE,

    /** The key used to indicate the data type of 'VALUE', at the top level and in samples */
    VALUE_TYPE,

    /** The key used for top-level (start) time and sample time */
    TIME,

    /** The key used for sample containers */
    SAMPLES,

    /** The key used for top-level count */
    COUNT,

    /** The key used for top-level depth */
    DEPTH,

    /** The key used for top-level end time */
    END,

    /** The key used for top-level ids */
    ID,

    /** The key used for child containers */
    CHILDREN
}