package soil.encoding.json;

import java.nio.charset.StandardCharsets;

final class JsonDecoder {

    private final byte[] buf;
    private int i;

    public JsonDecoder(byte[] data) {
        this.buf = data;
    }

    /**
     * Return the remaining content of the buffer.
     * @return The remaining string
     */
    public String remainingString() {
        return new String(buf, i, buf.length - i, StandardCharsets.UTF_8);
    }

    // ------------------------
    // structure
    // ------------------------

    public void beginObject() throws IllegalStateException {
        skipWhitespace();
        expect('{');
    }

    public boolean hasNextField() throws IllegalStateException {
        skipWhitespace();
        char n = peek();
        if (n == '}') {
            i++;
            return false;
        }
        if (n == ',') {
            i++;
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
            i++;
            return false;
        }
        if (n == ',') {
            i++;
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

    private void readUnicodeEscape(StringBuilder sb) {
        char high = readUnicodeEscape();

        if (Character.isHighSurrogate(high)) {
            if (next() != '\\' || next() != 'u') {
                error("Expected low surrogate");
            }

            char low = readUnicodeEscape();

            if (!Character.isLowSurrogate(low)) {
                error("Invalid low surrogate");
            }

            sb.appendCodePoint(Character.toCodePoint(high, low));
            return;
        }

        if (Character.isLowSurrogate(high)) {
            error("Unexpected low surrogate");
        }

        sb.append(high);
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
        int start = i;

        while (i < buf.length) {
            byte c = buf[i];
            if ((c < '0' || c > '9') && c != '-') {
                break;
            }
            i++;
        }

        return Long.parseLong(new String(buf, start, i - start, StandardCharsets.UTF_8));
    }

    public Number readNumber() throws NumberFormatException {
        int start = i;

        while (i < buf.length) {
            byte c = buf[i];
            if ("-0123456789.eE+".indexOf(c) < 0) {
                break;
            }
            i++;
        }

        String s = new String(buf, start, i - start, StandardCharsets.UTF_8);

        if (s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0) {
            return Double.parseDouble(s);
        }

        return Long.parseLong(s);
    }

    public double readDouble() throws NumberFormatException {
        int start = i;

        while (i < buf.length) {
            byte c = buf[i];
            if ("-0123456789.eE+".indexOf(c) < 0) {
                break;
            }
            i++;
        }

        String s = new String(buf, start, i - start, StandardCharsets.UTF_8);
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

    // ------------------------
    // skip (important!)
    // ------------------------

    public void skipValue() throws IllegalStateException {
        skipWhitespace();
        char c = peek();

        // Skip object
        if (c == '{') {
            int depth = 0;
            do {
                char ch = (char) buf[i++];
                if (ch == '{') { depth++; }
                else if (ch == '}') { depth--; }
            } while (depth > 0);
            return;
        }
        // Skip array
        if (c == '[') {
            int depth = 0;
            do {
                char ch = (char) buf[i++];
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
        while (i < buf.length) {
            char ch = (char) buf[i];
            if (",}] \n\r\t".indexOf(ch) >= 0) {
                break;
            }
            i++;
        }
    }

    // MARK: Helpers

    private void skipWhitespace() {
        while (i < buf.length) {
            byte c = buf[i];
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                i++;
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
        if (i >= buf.length) {
            throw new IllegalStateException("JSON payload ended prematurely");
        }
        return (char) buf[i];
    }

    private char next() throws IllegalStateException {
        char n = peek();
        i += 1;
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
        int start = i;
        char[] chars = s.toCharArray();
        if (i + chars.length >= buf.length) {
            return false;
        }
        for (char c : s.toCharArray()) {
            if (next() == c) {
                continue;
            }
            i = start;
            return false;
        }
        return true;
    }

    private void error(String msg) throws IllegalStateException {
        throw new IllegalStateException(msg + " at " + i);
    }
}
