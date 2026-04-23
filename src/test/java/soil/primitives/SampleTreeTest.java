package soil.primitives;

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
    void testMutableTreeConversion() {
        MutableSampleTree mutable = new MutableSampleTree();
        Sample sample = new Sample(new Value.DoubleValue(3.14));
        mutable.insert(List.of(sample), new Path("sensor", "temperature"));

        SampleTree immutable = mutable.toImmutable();
        assertEquals(sample, immutable.children().get("sensor").children().get("temperature").samples().getFirst());
    }
}
