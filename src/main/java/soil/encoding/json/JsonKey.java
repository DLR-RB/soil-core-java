package soil.encoding.json;

/**
 * The json field names used for the compact JSON encoding.
 */
public class JsonKey {

    private JsonKey() {}

    /** The key used for the top-level message type */
    public static final String MESSAGE_TYPE = "message";

    /** The key used for the top-level path */
    public static final String PATH = "path";

    /** The key used for top-level and sample values */
    public static final String VALUE = "value";

    /** The key used to indicate the data type of 'VALUE', at the top level and in samples */
    public static final String VALUE_TYPE = "type";

    /** The key used for top-level (start) time and sample time */
    public static final String TIME = "time";

    /** The key used for sample containers */
    public static final String SAMPLES = "samples";

    /** The key used for top-level count */
    public static final String COUNT = "count";

    /** The key used for top-level depth */
    public static final String DEPTH = "depth";

    /** The key used for top-level end time */
    public static final String END = "end";

    /** The key used for top-level ids */
    public static final String ID = "id";

    /** The key used for child containers */
    public static final String CHILDREN = "children";
}