package de.dlr.soil.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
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
                Value.PathValue,
                Value.ListValue,
                Value.MapValue {

    /**
     * Return the ValueType corresponding to this Value
     * @return The type of the contained value
     * */
    ValueType getValueType();

    /**
     * The raw, untyped object stored in the value.
     * The object is null for a NullValue.
     * @return The raw value contained in the value
     */
    @Nullable Object rawValue();

    /**
     * Check if the stored value matches a type
     * @param type The type to check
     * @return true, if the value matches the type
     */
    default boolean is(Class<?> type) {
        return type.isInstance(rawValue());
    }

    /**
     * Get a value as a given class
     * @param type The type expected for the value
     * @return The value, or null, if the contained type doesn't match
     * @param <T> The expected return type
     */
    default <T> @Nullable T as(Class<T> type) {
        if (!is(type)) {
            return null;
        }
        return type.cast(rawValue());
    }

    /**
     * A value containing null
     */
    record NullValue() implements Value {

        @Override
        public @Nullable Object rawValue() {
            return null;
        }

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
        public @NotNull Object rawValue() {
            return value;
        }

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
        public @NotNull Object rawValue() {
            return value;
        }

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
        public @NotNull Object rawValue() {
            return value;
        }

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
        public @NotNull Object rawValue() {
            return value;
        }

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

        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }
    }

    /**
     * A value containing a path
     * @param value The contained path
     */
    record PathValue(Path value) implements Value {

        @Override
        public @NotNull Object rawValue() {
            return value;
        }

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
     * A value containing a list of values
     * @param value The contained list
     */
    record ListValue(List<Value> value) implements Value {

        @Override
        public @NotNull Object rawValue() {
            return value;
        }

        @Override
        public ValueType getValueType() {
            return ValueType.LIST;
        }

        @Override
        public @NotNull String toString() {
            return value.stream()
                    .map(Object::toString)
                    .collect(Collectors.joining(", ", "[", "]"));
        }
    }

    /**
     * A value containing a map of values with string keys
     * @param value The contained map
     */
    record MapValue(Map<String, Value> value) implements Value {

        /**
         * Create a map value. Keys that are equivalent (see {@link Names}) are the same key, the last entry is used.
         */
        public MapValue {
            value = Names.normalizeKeys(value);
        }

        @Override
        public @NotNull Object rawValue() {
            return value;
        }

        @Override
        public ValueType getValueType() {
            return ValueType.MAP;
        }

        @Override
        public @NotNull String toString() {
            return value.entrySet().stream()
                    .map(s -> s.getKey() + " = " + s.getValue())
                    .collect(Collectors.joining(", ", "{", "}"));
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
     * Get the contained list, if present
     * @return The contained list, or null
     */
    default @Nullable List<Value> listValue() {
        if (this instanceof ListValue(List<Value> value)) {
            return value;
        }
        return null;
    }

    /**
     * Get the contained map, if present
     * @return The contained map, or null
     */
    default @Nullable Map<String,Value> mapValue() {
        if (this instanceof MapValue(Map<String, Value> value)) {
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

    /**
     * Create a map value
     * @param map The map to wrap in the value
     * @return The map value
     */
    static Value of(Map<String, Value> map) {
        return new MapValue(map);
    }

    /**
     * Create a list value
     * @param list The list to wrap
     * @return The list value
     */
    static Value of(List<Value> list) {
        return new ListValue(list);
    }

    /**
     * Create a value from an untyped raw value
     * @param raw The value to box
     * @return The wrapped value. NullValue for any unsupported types
     */
    static @NotNull Value ofRaw(@Nullable Object raw) {
        return switch (raw) {
            case null -> Value.nullValue();
            case Long v -> Value.of(v);
            case Double v -> Value.of(v);
            case String v -> Value.of(v);
            case byte[] v -> Value.of(v);
            case Path v -> Value.of(v);
            case List<?> v when v.stream().allMatch(e -> e instanceof Value) -> {
                List<Value> list = new ArrayList<>(v.size());
                for (Object element : v) {
                    list.add((Value) element);
                }
                yield Value.of(list);
            }
            case Map<?, ?> v when v.entrySet().stream()
                    .allMatch(e -> e.getKey() instanceof String && e.getValue() instanceof Value) -> {
                Map<String, Value> map = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : v.entrySet()) {
                    map.put((String) e.getKey(), (Value) e.getValue());
                }
                yield Value.of(map);
            }
            default -> Value.nullValue();
        };
    }
}