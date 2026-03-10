package soil.primitives;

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

    /** Return the ValueType corresponding to this Value */
    ValueType getValueType();

    record NullValue() implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.NULL;
        }

        @Override
        public String toString() {
            return "null";
        }
    }

    record IntegerValue(long value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.INTEGER;
        }

        @Override
        public String toString() {
            return value + " (int)";
        }
    }

    record DoubleValue(double value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.DOUBLE;
        }

        @Override
        public String toString() {
            return value + " (double)";
        }
    }

    record StringValue(@NotNull String value) implements Value {
        @Override
        public ValueType getValueType() {
            return ValueType.STRING;
        }

        @Override
        public String toString() {
            return "'" + value + "'";
        }
    }

    record DataValue(@NotNull byte[] value) implements Value {
        public DataValue(byte[] value) {
            this.value = value == null ? new byte[0] : Arrays.copyOf(value, value.length);
        }

        public byte[] value() {
            // return a copy to prevent external mutation
            return Arrays.copyOf(value, value.length);
        }

        @Override
        public ValueType getValueType() {
            return ValueType.DATA;
        }

        @Override
        public String toString() {
            return "0x" + HexFormat.of().formatHex(value);
        }
    }

    record PathValue(Path value) implements Value {
        public PathValue(@NotNull Path value) {
            // Defensive copy + unmodifiable wrapper
            this.value = value.copy();
        }

        @Override
        public ValueType getValueType() {
            return ValueType.PATH;
        }

        @Override
        public String toString() {
            return value.getComponents().stream()
                .map(s -> "\"" + s + "\"")
                .collect(Collectors.joining(", ", "[", "]"));
        }
    }

    default boolean isNull() {
        return (this instanceof NullValue);
    }

    default @Nullable Long integerValue() {
        if (this instanceof IntegerValue v) {
            return v.value();
        }
        return null;
    }

    default @Nullable Double doubleValue() {
        if (this instanceof DoubleValue v) {
            return v.value();
        }
        return null;
    }

    default @Nullable String stringValue() {
        if (this instanceof StringValue v) {
            return v.value();
        }
        return null;
    }

    default @Nullable byte[] dataValue() {
        if (this instanceof DataValue v) {
            return v.value();
        }
        return null;
    }

    default @Nullable Path pathValue() {
        if (this instanceof PathValue v) {
            return v.value();
        }
        return null;
    }

    static Value nullValue() {
        return new NullValue();
    }

    static Value of(long value) {
        return new IntegerValue(value);
    }

    static Value of(double value) {
        return new DoubleValue(value);
    }

    static Value of(@NotNull String value) {
        if (value == null) {
            return new NullValue();
        }
        return new StringValue(value);
    }

    static Value of(@NotNull byte[] value) {
        if (value == null) {
            return new NullValue();
        }
        return new DataValue(value);
    }

    static Value of(@NotNull Path value) {
        if (value == null) {
            return new NullValue();
        }
        return new PathValue(value);
    }

    static Value ofPath(String... value) {
        return new PathValue(new Path(value));
    }
}