package de.dlr.soil.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TreeTest {

    @Test
    public void testNodeCount() {
        Tree<Long> tree = new Tree<>();

        assertEquals(0, tree.numberOfValues());

        tree.value = 123L;
        assertEquals(1, tree.numberOfValues());

        Tree<Long> child = tree.createChild("some");
        assertEquals(0, child.numberOfValues());
        assertEquals(1, tree.numberOfValues());

        child.value = 456L;
        assertEquals(1, child.numberOfValues());
        assertEquals(2, tree.numberOfValues());
    }
}
