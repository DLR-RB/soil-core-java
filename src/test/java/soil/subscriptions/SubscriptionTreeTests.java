package soil.subscriptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import soil.primitives.Sample;
import soil.primitives.SampleTree;
import soil.primitives.Value;

public class SubscriptionTreeTests {

    @Test
    void testFindInList() {
        List<Long> list = new ArrayList<>();
        list.add(1l);
        list.add(null);

        Optional<Optional<Long>> largerZero = SubscriptionTree.findDepthInList(list, 0);
        assert(largerZero.isPresent());
        Optional<Long> largerZeroValue = largerZero.get();
        assert(largerZeroValue.isPresent());
        assertEquals(1l, largerZeroValue.get());

        Optional<Optional<Long>> largerOne = SubscriptionTree.findDepthInList(list, 2);
        assert(largerOne.isPresent());
        Optional<Long> largerOneValue = largerOne.get();
        assert(largerOneValue.isEmpty());
    }

    @Test
    void rootIncluded() {
        SampleTree original = new SampleTree(
            List.of(new Sample(Value.of("root")))
        );

        SubscriptionTree rootSubscriptions = new SubscriptionTree();
        rootSubscriptions.include(null);

        SampleTree reduced = rootSubscriptions.reduce(original);
        assertNotNull(reduced);
        assertEquals(1, reduced.samples().size());
    }

    @Test
    void rootExcludeInChildKeepSub() {
        SampleTree original = new SampleTree(
            List.of(new Sample(Value.of("root"))),
            Map.of("a", new SampleTree(
                    List.of(new Sample(Value.of("a"))),
                    Map.of("c", new SampleTree(
                        List.of(new Sample(Value.of("c")))
                    ))
                ), "b", new SampleTree(
                    List.of(new Sample(Value.of("b"))),
                    Map.of("d", new SampleTree(
                        List.of(new Sample(Value.of("d")))
                    ))
                )
            )
        );

        SubscriptionTree rootSubscriptions = new SubscriptionTree();
        rootSubscriptions.include(null);

        SubscriptionTree aSubscriptions = rootSubscriptions.createChild("a");
        aSubscriptions.exclude(0l);

        SampleTree reduced = rootSubscriptions.reduce(original);
        assertNotNull(reduced);
        assertEquals(1, reduced.samples().size());
        assertEquals(2, reduced.children().size());

        SampleTree a = reduced.children().get("a");
        assertEquals(0, a.samples().size());
        assertEquals(1, a.children().size());

        SampleTree c = a.children().get("c");
        assertEquals(1, c.samples().size());
        assertEquals(0, c.children().size());

        SampleTree b = reduced.children().get("b");
        assertEquals(1, b.samples().size());
        assertEquals(1, b.children().size());

        SampleTree d = b.children().get("d");
        assertEquals(1, d.samples().size());
        assertEquals(0, d.children().size());
    }
}
