package soil.encoding.json;

record RawJsonValue(byte[] buf, int start, int end) {

    int length() {
        return end - start;
    }
}
