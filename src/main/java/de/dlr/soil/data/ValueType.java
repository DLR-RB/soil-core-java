package de.dlr.soil.data;

/**
 * An enum indicating the primitive value types
 */
public enum ValueType {

    /** The absence of a value, represented as null */
    NULL,

    /** Unspecified binary data, represented as byte[] */
    DATA,

    /** A signed integer, represented as long */
    INTEGER,

    /** A decimal value, represented as double */
    DOUBLE,

    /** A textual value, represented as String */
    STRING,

    /** A path value, represented as Path (containing a list of strings) */
    PATH,

    /** A list of values, represented as List&lt;Value&gt; */
    LIST,

    /** A map of string keys to values, represented as Map&lt;String, Value&gt; */
    MAP,
}
