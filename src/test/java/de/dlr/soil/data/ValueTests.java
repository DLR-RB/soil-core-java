package de.dlr.soil.data;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;


public class ValueTests {

    @Test
    void testValuesEqual() {
        assertEquals(Value.of(123), Value.of(123));
        assertEquals(Value.of(123.0), Value.of(123.0));
        assertEquals(Value.of("123"), Value.of("123"));
        assertEquals(Value.ofPath("123"), Value.ofPath("123"));

        byte[] a = {1, 2, 3, 4};
        byte[] b = {1, 2, 3, 4};
        assertEquals(Value.of(a), Value.of(b));
        assertEquals(Value.nullValue(), Value.nullValue());
    }

    @Test
    void testValueExtraction() {
        Value opaque = Value.of(123);
        Long integer = opaque.as(Long.class);
        assertNotNull(integer);
        assertEquals(123, integer);

        Double d = opaque.as(Double.class);
        assertNull(d);
    }

    @Test
    void testValueBoxing() {
        Double raw = 3.14;
        Value boxed = Value.ofRaw(raw);
        assertNotNull(boxed.doubleValue());
        assertEquals(raw, boxed.doubleValue());

        Integer integer = 123;
        Value boxedInt = Value.ofRaw(integer);
        assertNotNull(boxedInt);
        assertEquals(ValueType.NULL, boxedInt.getValueType());
        assertEquals(Value.nullValue(), boxedInt);
    }

    @Test
    void testRawValueRoundTrip() {
        List<Value> values = List.of(
                Value.nullValue(), Value.of(1), Value.of(2.5), Value.of("s"), Value.of(new byte[]{1, 2}),
                Value.of(Path.of("a", "b")),
                Value.of(List.of(Value.of(1), Value.of("x"))),
                Value.of(Map.of("k", Value.of(1))));
        for (Value value : values) {
            assertEquals(value, Value.ofRaw(value.rawValue()), value.toString());
        }
        // Lists and maps with non-value elements are not supported
        assertEquals(Value.nullValue(), Value.ofRaw(List.of(1, 2)));
        assertEquals(Value.nullValue(), Value.ofRaw(Map.of(1, Value.of(1))));
    }

    @Test
    void testEqualDataHasEqualHashCode() {
        Value first = Value.of(new byte[]{1, 2});
        Value second = Value.of(new byte[]{1, 2});
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }
}
