package soil.primitives;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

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
}
