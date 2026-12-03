package de.dlr.soil.subscriptions;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import static org.junit.jupiter.api.Assertions.*;

public class SubscriptionTreeTests {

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
        aSubscriptions.exclude(0L);

        SampleTree reduced = rootSubscriptions.reduce(original);
        assertNotNull(reduced);
        assertEquals(1, reduced.samples().size());
        assertEquals(2, reduced.children.size());

        SampleTree a = reduced.children.get("a");
        assertEquals(0, a.samples().size());
        assertEquals(1, a.children.size());

        SampleTree c = a.children.get("c");
        assertEquals(1, c.samples().size());
        assertEquals(0, c.children.size());

        SampleTree b = reduced.children.get("b");
        assertEquals(1, b.samples().size());
        assertEquals(1, b.children.size());

        SampleTree d = b.children.get("d");
        assertEquals(1, d.samples().size());
        assertEquals(0, d.children.size());
    }

    @Test
    void testExactIncludeDepth() {
        SampleTree original = new SampleTree(
                Map.of("a", new SampleTree(
                        Map.of("b", new SampleTree(Value.of(123)))
                ))
        );

        SubscriptionTree rootSubscriptions = new SubscriptionTree();
        rootSubscriptions.include(2L);

        SampleTree reduced = rootSubscriptions.reduce(original);
        assertNotNull(reduced);
        assertFalse(reduced.isEmpty());
    }


    @Test
    void testBelowIncludeDepth() {
        SampleTree original = new SampleTree(
                Map.of("a", new SampleTree(
                        Map.of("b", new SampleTree(
                                Map.of("c", new SampleTree(Value.of(123)))
                        ))
                ))
        );

        SubscriptionTree rootSubscriptions = new SubscriptionTree();
        rootSubscriptions.include(2L);

        SampleTree reduced = rootSubscriptions.reduce(original);
        assertNull(reduced);
    }
}
