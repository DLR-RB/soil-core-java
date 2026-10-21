package soil.encoding.json;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class JsonEncoder {

    private @NotNull StringBuilder json;

    /// Indicate if a comma separator is needed before adding a field or array element
    private boolean needsSeparator = false;

    public JsonEncoder(int capacity) {
        // Prepare the generator reference for the other functions
        json = new StringBuilder(capacity);
    }

    public JsonEncoder() {
        // Prepare the generator reference for the other functions
        json = new StringBuilder(256);
    }

    public byte[] getBytes() {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    public void reset() {
        json = new StringBuilder(json.capacity());
        needsSeparator = false;
    }

    /** Add path if not empty, as list of strings */
    public void writeStringArrayProperty(List<String> list, String property) {
        writePropertyForValue(property);
        writeStringArray(list);
    }

    /** Add path if not empty, as list of strings */
    public void writeStringArray(List<String> list) {
        writeStartArray();
        for (String s : list) {
            writeString(s);
        }
        writeEndArray();
    }

    public void writeIntegerProperty(@Nullable Long value, String property) {
        if (value == null) {
            return;
        }
        writePropertyForValue(property);
        writeNumber(value.intValue());
    }

    public void writeInstantProperty(@Nullable Instant time, String property) {
        if (time == null) {
            return;
        }
        double value = ((double) time.getEpochSecond()) + ((double) time.getNano()) / 1e9;
        writePropertyForValue(property);
        writeNumber(value);
    }

    // MARK: Generic JSON functions

    private String quote(String s) {
        StringBuilder b = new StringBuilder(s.length() + 2);
        b.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> b.append(c);
            }
        }
        b.append('"');
        return b.toString();
    }

    /**
     * Add a comma separator if required,
     * to be called before writing inside an array.
     */
    public void addSeparatorIfNeeded() {
        if (needsSeparator) {
            json.append(',');
            needsSeparator = false;
        }
    }

    public void writeStartObject() {
        addSeparatorIfNeeded();
        json.append('{');
        needsSeparator = false;
    }

    public void writeEndObject() {
        json.append('}');
        needsSeparator = true;
    }

    public void writeStartArray() {
        json.append('[');
        needsSeparator = false;
    }

    public void writeEndArray() {
        json.append(']');
        needsSeparator = true;
    }

    public void writeString(String value) {
        addSeparatorIfNeeded();
        json.append(quote(value));
        needsSeparator = true;
    }

    public void writeArrayPropertyStart(String propertyName) {
        writePropertyForValue(propertyName);
        writeStartArray();
        // Separator already set to false
    }

    public void writeNumber(double value) {
        addSeparatorIfNeeded();
        String s = BigDecimal.valueOf(value).toPlainString();
        json.append(s);
        needsSeparator = true;
    }

    public void writeNumber(long value) {
        addSeparatorIfNeeded();
        json.append(value);
        needsSeparator = true;
    }

    public void writeNumber(int value) {
        addSeparatorIfNeeded();
        json.append(value);
        needsSeparator = true;
    }

    public void writeNull() {
        addSeparatorIfNeeded();
        json.append("null");
        needsSeparator = true;
    }

    public void writeBinary(byte[] data) {
        addSeparatorIfNeeded();
        String base64 = Base64.getEncoder().encodeToString(data);
        json.append('\"').append(base64).append('\"');
        needsSeparator = true;
    }

    public void writePropertyForValue(String property) {
        addSeparatorIfNeeded();
        json.append('"').append(property).append('"').append(':');
        // Separator already set to false
    }

    public void writeEscapedPropertyForValue(String property) {
        addSeparatorIfNeeded();
        String escaped = escapeJsonString(property);
        json.append(escaped).append(':');
    }

    private static String escapeJsonString(String s) {
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int)c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
