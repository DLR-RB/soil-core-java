package de.dlr.soil.utils;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ByteRingBufferTests {

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    @Test
    void addAndRemoveWithWrapAround() {
        ByteRingBuffer ring = new ByteRingBuffer(5);
        assertEquals(4, ring.add(bytes(1, 2, 3, 4)));
        assertArrayEquals(bytes(1, 2, 3), ring.readBytes(3));
        // Wraps around the end of the internal buffer
        assertEquals(4, ring.add(bytes(5, 6, 7, 8)));
        assertTrue(ring.isFull());
        assertEquals(0, ring.add(bytes(9)));
        assertEquals(4, ring.peek(0));
        assertEquals(8, ring.peek(4));
        assertArrayEquals(bytes(4, 5, 6, 7, 8), ring.remainingBytes());
        assertTrue(ring.isEmpty());
    }

    @Test
    void addIsLimitedToCapacity() {
        ByteRingBuffer ring = new ByteRingBuffer(3);
        assertEquals(3, ring.add(bytes(1, 2, 3, 4, 5)));
        assertEquals(0, ring.remainingCapacity());
    }

    @Test
    void findSequenceAcrossWrapAround() {
        ByteRingBuffer ring = new ByteRingBuffer(6);
        ring.add(bytes(0, 0, 0, 0));
        ring.discard(4);
        ring.add(bytes(9, 9, 0xAA, 0x55, 1));
        assertEquals(2, ring.findSequence(bytes(0xAA, 0x55)));
        assertEquals(-1, ring.findSequence(bytes(0x55, 0xAA)));
        assertEquals(-1, ring.findSequence(new byte[0]));
    }

    @Test
    void readBytesWithTooFewBytes() {
        ByteRingBuffer ring = new ByteRingBuffer(4);
        ring.add(bytes(1));
        assertNull(ring.readBytes(2));
        assertEquals(1, ring.available());
    }

    @Test
    void invalidArgumentsAreRejected() {
        ByteRingBuffer ring = new ByteRingBuffer(4);
        ring.add(bytes(1, 2));
        assertThrows(IllegalArgumentException.class, () -> ring.peek(2));
        assertThrows(IllegalArgumentException.class, () -> ring.peek(-1));
        assertThrows(IllegalArgumentException.class, () -> ring.discard(-1));
        assertThrows(IllegalArgumentException.class, () -> new ByteRingBuffer(0));
        assertEquals(2, ring.available());
        ring.discard(5);
        assertTrue(ring.isEmpty());
    }

    @Test
    void slicesAreReadOnlyViews() {
        ByteRingBuffer ring = new ByteRingBuffer(4);
        ring.add(bytes(1, 2, 3));
        ReadableBuffer slice = ring.readSlice(2);
        assertEquals(1, ring.available());
        assertEquals(2, slice.available());
        assertEquals(1, slice.peek(0));
        assertThrows(UnsupportedOperationException.class, () -> ((ByteRingBuffer) slice).add(bytes(7)));
        assertArrayEquals(bytes(1, 2), slice.remainingBytes());
        assertArrayEquals(bytes(3), ring.remainingBytes());
    }

    @Test
    void readFromStream() throws IOException {
        ByteRingBuffer ring = new ByteRingBuffer(4);
        ring.add(bytes(1, 2, 3));
        ring.discard(3);
        // Tail is now at index 3, so the stream read wraps around
        int read = ring.readFromStream(new ByteArrayInputStream(bytes(4, 5, 6, 7, 8)));
        assertEquals(4, read);
        assertArrayEquals(bytes(4, 5, 6, 7), ring.remainingBytes());
        assertEquals(-1, ring.readFromStream(new ByteArrayInputStream(new byte[0])));
    }
}
