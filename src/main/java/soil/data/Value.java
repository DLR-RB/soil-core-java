package soil.data;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 A primitive value.
 */
public sealed interface Value
        permits Value.NullValue,
                Value.IntegerValue,
                Value.DoubleValue,
                Value.StringValue,
                Value.DataValue,
                Value.PathValue {

    /**
     * Return the ValueType corresponding to this Value
     * @return The type of the contained value
     * */
    ValueType getValueType();

    /**
     * A value containing null
     */
    record NullValue() implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.NULL;
        }

        @Override
        public @NotNull String toString() {
            return "null";
        }
    }

    /**
     * A value containing an integer
     * @param value The contained integer
     */
    record IntegerValue(long value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.INTEGER;
        }

        @Override
        public @NotNull String toString() {
            return value + " (int)";
        }
    }

    /**
     * A value containing a double
     * @param value The contained double
     */
    record DoubleValue(double value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.DOUBLE;
        }

        @Override
        public @NotNull String toString() {
            return value + " (double)";
        }
    }

    /**
     * A value containing a string
     * @param value The contained string
     */
    record StringValue(@NotNull String value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.STRING;
        }

        @Override
        public @NotNull String toString() {
            return "'" + value + "'";
        }
    }

    /**
     * A value containing data
     * @param value The contained data
     */
    record DataValue(byte @NotNull [] value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.DATA;
        }

        @Override
        public @NotNull String toString() {
            return "0x" + HexFormat.of().formatHex(value);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if ((obj instanceof DataValue(byte[] value1))) {
                return Arrays.equals(value, value1);
            }
            return false;
        }
    }

    /**
     * A value containing a path
     * @param value The contained path
     */
    record PathValue(Path value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.PATH;
        }

        @Override
        public @NotNull String toString() {
            return value.getComponents().stream()
                .map(s -> "\"" + s + "\"")
                .collect(Collectors.joining(", ", "[", "]"));
        }
    }

    /**
     * Check if the value contains null
     * @return true, if the value contains null
     */
    default boolean isNull() {
        return (this instanceof NullValue);
    }

    /**
     * Get the contained integer, if present
     * @return The contained integer, or null
     */
    default @Nullable Long integerValue() {
        if (this instanceof IntegerValue(long value)) {
            return value;
        }
        return null;
    }

    /**
     * Get the contained double, if present
     * @return The contained double, or null
     */
    default @Nullable Double doubleValue() {
        if (this instanceof DoubleValue(double value)) {
            return value;
        }
        return null;
    }

    /**
     * Get the contained string, if present
     * @return The contained string, or null
     */
    default @Nullable String stringValue() {
        if (this instanceof StringValue(String value)) {
            return value;
        }
        return null;
    }

    /**
     * Get the contained data, if present
     * @return The contained data, or null
     */
    default byte @Nullable [] dataValue() {
        if (this instanceof DataValue(byte[] value)) {
            return value;
        }
        return null;
    }

    /**
     * Get the contained path, if present
     * @return The contained path, or null
     */
    default @Nullable Path pathValue() {
        if (this instanceof PathValue(Path value)) {
            return value;
        }
        return null;
    }

    /**
     * Create a value containing null
     * @return A value containing null
     */
    static Value nullValue() {
        return new NullValue();
    }

    /**
     * Create a value containing an integer
     * @param value The integer to wrap
     * @return A value containing the integer
     */
    static Value of(long value) {
        return new IntegerValue(value);
    }

    /**
     * Create a value containing a double
     * @param value The double to wrap
     * @return A value containing the double
     */
    static Value of(double value) {
        return new DoubleValue(value);
    }

    /**
     * Create a value containing a string
     * @param value The string to wrap
     * @return A value containing the string
     */
    static Value of(String value) {
        if (value == null) {
            return new NullValue();
        }
        return new StringValue(value);
    }

    /**
     * Create a value containing data
     * @param value The data to wrap
     * @return A value containing the data
     */
    static Value of(byte [] value) {
        if (value == null) {
            return new NullValue();
        }
        return new DataValue(value);
    }

    /**
     * Create a value containing a path
     * @param path The path to wrap
     * @return A value containing the path
     */
    static Value of(Path path) {
        if (path == null) {
            return new NullValue();
        }
        return new PathValue(path);
    }

    /**
     * Create a path value
     * @param components The components of the path
     * @return A value containing the path
     */
    static Value ofPath(String... components) {
        return new PathValue(new Path(components));
    }
}