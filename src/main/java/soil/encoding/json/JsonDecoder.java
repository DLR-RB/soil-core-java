package soil.encoding.json;

import java.nio.charset.StandardCharsets;

final class JsonDecoder {

    private byte[] buf;
    private int index;
    private int end;

    public JsonDecoder() {
        buf = new byte[0];
    }

    public JsonDecoder(byte[] data) {
        this.buf = data;
        this.index = 0;
        this.end = data.length;
    }

    /**
     * Create a decoder from an array slice
     * @param data The original array
     * @param offset The start offset into the array
     * @param length The number of bytes from the offset to consider
     */
    public JsonDecoder(byte[] data, int offset, int length) {
        this.buf = data;
        this.index = offset;
        this.end = offset + length;
    }

    public void load(byte[] data, int offset, int length) {
        this.buf = data;
        this.index = offset;
        this.end = offset + length;
    }

    public void load(byte[] data) {
        this.buf = data;
    }

    public void load(RawJsonValue value) {
        this.buf = value.buf();
        this.index = value.start();
        this.end = value.end();
    }

    /**
     * Return the remaining content of the buffer.
     * @return The remaining string
     */
    public String remainingString() {
        return new String(buf, index, end - index, StandardCharsets.UTF_8);
    }

    // MARK: Structure

    public void beginObject() throws IllegalStateException {
        skipWhitespace();
        expect('{');
    }

    public boolean hasNextField() throws IllegalStateException {
        skipWhitespace();
        char n = peek();
        if (n == '}') {
            index++;
            return false;
        }
        if (n == ',') {
            index++;
        }
        return true;
    }

    public String nextFieldName() throws IllegalStateException {
        String name = readString();
        skipWhitespace();
        expect(':');
        skipWhitespace();
        return name;
    }

    public void beginArray() throws IllegalStateException {
        skipWhitespace();
        expect('[');
    }

    /**
     * Check if another array element exists.
     * <br>
     * If no more elements are available, then the parser advances past the array end element.
     * @return true, if another element is available.
     * @throws IllegalStateException if the JSON payload ended prematurely
     */
    public boolean hasNextArrayElement() throws IllegalStateException {
        skipWhitespace();
        char n = peek();
        if (n == ']') {
            index++;
            return false;
        }
        if (n == ',') {
            index++;
        }
        return true;
    }

    // MARK: Primitives

    public String readString() throws IllegalStateException {
        skipWhitespace();
        expect('"');

        StringBuilder sb = new StringBuilder();

        while (true) {
            char c = next();

            if (c == '"') {
                return sb.toString();
            }

            if (c == '\\') {
                readEscape(sb);
            } else {
                appendRegularCharacter(sb, c);
            }
        }
    }

    private void readEscape(StringBuilder sb) {
        char escape = next();

        switch (escape) {
            case '"'  -> sb.append('"');
            case '\\' -> sb.append('\\');
            case '/'  -> sb.append('/');
            case 'b'  -> sb.append('\b');
            case 'f'  -> sb.append('\f');
            case 'n'  -> sb.append('\n');
            case 'r'  -> sb.append('\r');
            case 't'  -> sb.append('\t');
            case 'u'  -> sb.appendCodePoint(readUnicodeCharacter());

            default -> error("Bad escape: \\" + escape);
        }
    }

    private void appendRegularCharacter(StringBuilder sb, char c) {
        if (c < 0x20) {
            error("Unescaped control character in string");
        }

        sb.append(c);
    }

    private char readUnicodeEscape() {
        int value = 0;

        for (int i = 0; i < 4; i++) {
            char c = next();

            int digit = Character.digit(c, 16);
            if (digit == -1) {
                error("Invalid unicode escape");
            }

            value = (value << 4) | digit;
        }

        return (char) value;
    }

    private int readUnicodeCharacter() {
        char first = readUnicodeEscape();

        if (Character.isHighSurrogate(first)) {
            char second = readLowSurrogate();

            return Character.toCodePoint(first, second);
        }

        if (Character.isLowSurrogate(first)) {
            error("Unexpected low surrogate");
        }

        return first;
    }

    private char readLowSurrogate() {
        if (next() != '\\' || next() != 'u') {
            error("Expected low surrogate");
        }

        char second = readUnicodeEscape();

        if (!Character.isLowSurrogate(second)) {
            error("Invalid low surrogate");
        }

        return second;
    }

    public long readLong() throws NumberFormatException {
        int start = index;

        while (index < end) {
            byte c = buf[index];
            if ((c < '0' || c > '9') && c != '-') {
                break;
            }
            index++;
        }

        return Long.parseLong(new String(buf, start, index - start, StandardCharsets.UTF_8));
    }

    public Number readNumber() throws NumberFormatException {
        int start = index;

        while (index < end) {
            byte c = buf[index];
            if ("-0123456789.eE+".indexOf(c) < 0) {
                break;
            }
            index++;
        }

        String s = new String(buf, start, index - start, StandardCharsets.UTF_8);

        if (s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0) {
            return Double.parseDouble(s);
        }

        return Long.parseLong(s);
    }

    public double readDouble() throws NumberFormatException {
        int start = index;

        while (index < end) {
            byte c = buf[index];
            if ("-0123456789.eE+".indexOf(c) < 0) {
                break;
            }
            index++;
        }

        String s = new String(buf, start, index - start, StandardCharsets.UTF_8);
        return Double.parseDouble(s);
    }

    public boolean readBoolean() throws IllegalStateException {
        if (match("true")) { return true; }
        if (match("false")) { return false; }
        error("Expected boolean");
        return false;
    }

    public void readNull() throws IllegalStateException {
        expect("null");
    }

    public boolean isNull() throws IllegalStateException {
        skipWhitespace();
        if (peek() == 'n') {
            expect("null");
            return true;
        }
        return false;
    }

    public boolean isString() {
        return peek() == '"';
    }

    public boolean isArrayStart() {
        return peek() == '[';
    }

    public boolean isObjectStart() {
        return peek() == '{';
    }

    // MARK: Skipping

    public void skipValue() throws IllegalStateException {
        skipWhitespace();
        char c = peek();

        // Skip object
        if (c == '{') {
            int depth = 0;
            do {
                char ch = (char) buf[index++];
                if (ch == '{') { depth++; }
                else if (ch == '}') { depth--; }
            } while (depth > 0);
            return;
        }
        // Skip array
        if (c == '[') {
            int depth = 0;
            do {
                char ch = (char) buf[index++];
                if (ch == '[') { depth++; }
                else if (ch == ']') { depth--; }
            } while (depth > 0);
            return;
        }
        // Skip string
        if (c == '"') {
            readString();
            return;
        }

        // Skip until the next possible syntax element is reached.
        while (index < end) {
            char ch = (char) buf[index];
            if (",}] \n\r\t".indexOf(ch) >= 0) {
                break;
            }
            index++;
        }
    }

    // MARK: Values
    public RawJsonValue readRawValue() {
        skipWhitespace();

        int start = index;
        if (index >= buf.length) {
            throw new IllegalArgumentException("Expected JSON value at end of input");
        }

        byte first = buf[index];

        if (first == '{' || first == '[') {
            // Object or array: scan until its matching closing delimiter.
            int depth = 0;
            byte[] stack = new byte[buf.length - index];
            int stackSize = 0;
            boolean inString = false;
            boolean escaped = false;

            while (index < buf.length) {
                byte c = buf[index++];

                if (inString) {
                    if (escaped) {
                        escaped = false;
                    } else if (c == '\\') {
                        escaped = true;
                    } else if (c == '"') {
                        inString = false;
                    }
                    continue;
                }

                if (c == '"') {
                    inString = true;
                } else if (c == '{' || c == '[') {
                    stack[stackSize++] = c;
                    depth++;
                } else if (c == '}' || c == ']') {
                    if (stackSize == 0) {
                        throw new IllegalArgumentException("Unexpected closing delimiter at index " + (index - 1));
                    }

                    byte opening = stack[--stackSize];

                    if ((opening == '{' && c != '}') || (opening == '[' && c != ']')) {
                        throw new IllegalArgumentException("Mismatched delimiter at index " + (index - 1));
                    }

                    depth--;

                    if (depth == 0) {
                        break;
                    }
                }
            }

            if (depth != 0 || inString) {
                throw new IllegalArgumentException("Unterminated JSON value at index " + start);
            }
        } else if (first == '"') {
            // String: find its unescaped closing quote.
            index++;
            boolean escaped = false;
            boolean closed = false;

            while (index < buf.length) {
                byte c = buf[index++];

                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    closed = true;
                    break;
                }
            }

            if (!closed) {
                throw new IllegalArgumentException("Unterminated JSON string at index " + start);
            }
        } else {
            // Number, true, false, or null.
            while (index < buf.length) {
                byte c = buf[index];

                if (c == ',' || c == '}' || c == ']' || isWhitespace(c)) {
                    break;
                }
                index++;
            }
        }

        int end = index;

        if (start == end) {
            throw new IllegalArgumentException("Empty JSON value at index " + start);
        }
        return new RawJsonValue(buf, start, end);
    }

    private boolean isWhitespace(byte c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r';
    }

    // MARK: Helpers

    private void skipWhitespace() {
        while (index < end) {
            byte c = buf[index];
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                index++;
            } else {
                break;
            }
        }
    }

    /**
     * Check the next character without consuming
     * @return The next character in the string
     * @throws IllegalStateException if the JSON payload ended prematurely
     */
    private char peek() throws IllegalStateException {
        if (index >= end) {
            throw new IllegalStateException("JSON payload ended prematurely");
        }
        return (char) buf[index];
    }

    private char next() throws IllegalStateException {
        char n = peek();
        index += 1;
        return n;
    }

    private void expect(char c) throws IllegalStateException {
        char n = next();
        if (n != c) {
            error("Expected '" + c + "', got '" + n + "'");
        }
    }

    private void expect(String s) throws IllegalStateException {
        for (char c : s.toCharArray()) {
            expect(c);
        }
    }

    private boolean match(String s) {
        int start = index;
        char[] chars = s.toCharArray();
        if (index + chars.length >= end) {
            return false;
        }
        for (char c : s.toCharArray()) {
            if (next() == c) {
                continue;
            }
            index = start;
            return false;
        }
        return true;
    }

    private void error(String msg) throws IllegalStateException {
        throw new IllegalStateException(msg + " at " + index);
    }
}
