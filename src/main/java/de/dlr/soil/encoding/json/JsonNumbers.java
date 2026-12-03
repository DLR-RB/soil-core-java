package de.dlr.soil.encoding.json;

import java.math.BigDecimal;

import de.dlr.soil.encoding.DecodingException;

/**
 * Conversion of JSON numbers according to the decoding rules of the JSON encoding.
 */
final class JsonNumbers {

    private static final BigDecimal MIN_LONG = BigDecimal.valueOf(Long.MIN_VALUE);
    private static final BigDecimal MAX_LONG = BigDecimal.valueOf(Long.MAX_VALUE);

    private JsonNumbers() { }

    /**
     * Convert a number to a double.
     * Numbers too large for a double are converted to infinity.
     * @param number The JSON number
     * @return The double value
     */
    static double toDouble(JsonNode.JsonNumber number) {
        return Double.parseDouble(number.text());
    }

    /**
     * Convert a number to a 64-bit integer.
     * Values outside the range are clamped, and numbers with a fraction or exponent are accepted if they are whole.
     * @param number The JSON number
     * @return The integer value
     * @throws DecodingException if the number is not a whole number
     */
    static long toLong(JsonNode.JsonNumber number) throws DecodingException {
        String text = number.text();
        BigDecimal decimal;
        try {
            decimal = new BigDecimal(text);
        } catch (NumberFormatException | ArithmeticException e) {
            // Exponent out of range for BigDecimal
            double d = Double.parseDouble(text);
            if (Double.isInfinite(d)) {
                return d > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
            }
            throw new DecodingException("Number is not an integer: " + text);
        }
        if (decimal.compareTo(MAX_LONG) > 0) {
            return Long.MAX_VALUE;
        }
        if (decimal.compareTo(MIN_LONG) < 0) {
            return Long.MIN_VALUE;
        }
        if (decimal.signum() != 0 && decimal.stripTrailingZeros().scale() > 0) {
            throw new DecodingException("Number is not an integer: " + text);
        }
        return decimal.longValue();
    }
}
