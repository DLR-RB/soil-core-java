package soil.primitives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;


public class MutableSampleTreeTests {

    @Test
    void testGetContainedTree() {

        MutableSampleTree tree = new MutableSampleTree();
        MutableSampleTree child = tree.createChild("child");
        child.append(new Sample(Value.of(1)));
        MutableSampleTree a = child.createChild("a");
        a.append(new Sample(Value.of(2)));

        MutableSubTree contained = tree.containedTree();
        assertEquals(Path.of("child"), contained.path());
        assertEquals(1, contained.tree().samples().size());
    }
}
