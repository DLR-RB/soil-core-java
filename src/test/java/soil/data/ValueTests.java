package soil.data;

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
}
