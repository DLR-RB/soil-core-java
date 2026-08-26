package soil.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;


class SampleTreeTest {

    @Test
    void testEmptyTree() {
        SampleTree empty = new SampleTree();
        assertTrue(empty.isEmpty());
        assertEquals(0, empty.numberOfNodesWithSamples());
    }

    @Test
    void testTreeWithSamples() {
        Sample sample = new Sample(new Value.IntegerValue(5));
        SampleTree tree = new SampleTree(sample, Map.of("child", new SampleTree()));

        assertFalse(tree.isEmpty());
        assertEquals(1, tree.numberOfNodesWithSamples());
        assertEquals(sample, tree.samples().getFirst());
    }

    @Test
    void testGetContainedTree() {
        SampleTree tree = new SampleTree();
        SampleTree child = tree.createChild("child");
        child.append(new Sample(Value.of(1)));
        SampleTree a = child.createChild("a");
        a.append(new Sample(Value.of(2)));

        SubTree<SampleTree> contained = tree.containedTree();
        assertEquals(Path.of("child"), contained.path());
        assertEquals(1, contained.tree().samples().size());
    }
}
