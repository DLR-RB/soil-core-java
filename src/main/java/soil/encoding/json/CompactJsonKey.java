package soil.encoding.json;

/**
 * The json field names used for the compact JSON encoding.
 */
public class CompactJsonKey {

    private CompactJsonKey() {}

    /** The key used for the top-level message type */
    public static final String MESSAGE_TYPE = "m";

    /** The key used for the top-level path */
    public static final String PATH = "p";

    /** The key used for top-level and sample values */
    public static final String VALUE = "v";

    /** The key used to indicate the data type of 'VALUE' ('h' is for 'hint', since 't' is already used for TIME) */
    public static final String VALUE_TYPE = "h";

    /** The key used for top-level (start) time and sample time */
    public static final String TIME = "t";

    /** The key used for sample containers */
    public static final String SAMPLES = "s";

    /** The key used for top-level count */
    public static final String COUNT = "c";

    /** The key used for top-level depth */
    public static final String DEPTH = "d";

    /** The key used for top-level end time */
    public static final String END = "e";

    /** The key used for top-level ids */
    public static final String ID = "i";

    /** The key used for child containers ('n' is for 'nodes', because 'c' is already used for COUNT) */
    public static final String CHILDREN = "n";
}
