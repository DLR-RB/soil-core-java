package de.dlr.soil.data;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for sample selection, depth handling and deletion,
 * as specified in Messages.md ("Depth", "Range intervals and limiting", "Data deletion message")
 * and Model.md ("Sample").
 */
class SampleTreeQueryTest {

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    /** A node with samples at t=10, 20, 30, 40, 50 holding values 1..5 */
    private static SampleTree fiveSamples() {
        SampleTree tree = new SampleTree();
        for (int i = 1; i <= 5; i++) {
            tree.append(new Sample(Value.of(i), t(i * 10L)));
        }
        return tree;
    }

    private static List<Long> values(List<Sample> samples) {
        List<Long> result = new ArrayList<>();
        for (Sample s : samples) {
            result.add(((Value.IntegerValue) s.value()).value());
        }
        return result;
    }

    // MARK: Interval table (Messages.md "Range intervals and limiting")

    @Test
    void allSamplesDescendingWithoutBounds() {
        assertEquals(List.of(5L, 4L, 3L, 2L, 1L), values(fiveSamples().samples(null, null, null)));
    }

    @Test
    void startOnlyIsExclusiveAndAscending() {
        assertEquals(List.of(3L, 4L, 5L), values(fiveSamples().samples(t(20), null, null)));
    }

    @Test
    void endOnlyIsInclusiveAndDescending() {
        assertEquals(List.of(3L, 2L, 1L), values(fiveSamples().samples(null, t(30), null)));
    }

    @Test
    void startBeforeEndIsAscending() {
        assertEquals(List.of(2L, 3L, 4L), values(fiveSamples().samples(t(10), t(40), null)));
    }

    @Test
    void startAfterEndIsDescendingWithInclusiveEnd() {
        // end <= t < time
        assertEquals(List.of(3L, 2L), values(fiveSamples().samples(t(40), t(20), null)));
    }

    @Test
    void startEqualToEndSelectsNothing() {
        assertTrue(fiveSamples().samples(t(30), t(30), null).isEmpty());
    }

    // MARK: Count limit

    @Test
    void countWithoutBoundsTakesNewest() {
        // "The current value is requested with count = 1, and neither time nor end"
        assertEquals(List.of(5L, 4L), values(fiveSamples().samples(null, null, 2L)));
    }

    @Test
    void countWithStartTakesOldestAfterStart() {
        assertEquals(List.of(2L, 3L), values(fiveSamples().samples(t(10), null, 2L)));
    }

    @Test
    void newestSampleAtOrBeforeDate() {
        // "the newest sample at or before a date T is requested with end = T, count = 1"
        assertEquals(List.of(3L), values(fiveSamples().samples(null, t(30), 1L)));
        assertEquals(List.of(3L), values(fiveSamples().samples(null, t(35), 1L)));
    }

    @Test
    void countWithAscendingInterval() {
        assertEquals(List.of(2L, 3L), values(fiveSamples().samples(t(10), t(50), 2L)));
    }

    @Test
    void countWithDescendingInterval() {
        assertEquals(List.of(4L, 3L), values(fiveSamples().samples(t(50), t(10), 2L)));
    }

    @Test
    void countZeroSelectsNothing() {
        assertTrue(fiveSamples().samples(null, null, 0L).isEmpty());
        assertTrue(fiveSamples().samples(null, t(30), 0L).isEmpty());
        assertTrue(fiveSamples().samples(t(10), null, 0L).isEmpty());
    }

    @Test
    void negativeCountIsTreatedAsZero() {
        // Messages.md: "If an encoding allows negative numbers for these fields, then they are treated as 0"
        assertTrue(fiveSamples().samples(null, null, -1L).isEmpty());
        assertTrue(fiveSamples().samples(null, t(30), -1L).isEmpty());
        assertTrue(fiveSamples().samples(t(10), t(40), -1L).isEmpty());
    }

    @Test
    void hugeCountReturnsAll() {
        assertEquals(5, fiveSamples().samples(null, null, Long.MAX_VALUE).size());
        assertEquals(5, fiveSamples().samples(null, t(100), Long.MAX_VALUE).size());
        assertEquals(5, fiveSamples().samples(t(0), null, Long.MAX_VALUE).size());
    }

    @Test
    void selectedSamplesAreIndependentOfTree() {
        SampleTree tree = fiveSamples();
        List<Sample> selected = tree.samples(null, null, null);
        List<Sample> limited = tree.samples(t(10), t(40), null);
        tree.append(new Sample(Value.of(6), t(60)));
        tree.deleteSamples(null, null);
        assertEquals(5, selected.size());
        assertEquals(3, limited.size());
    }

    // MARK: Samples without timestamp (Model.md "Sample")

    @Test
    void samplesWithoutTimestampSortAtEndOfTime() {
        Sample untimed = new Sample(Value.of(0));
        Sample future = new Sample(Value.of(1), Instant.now().plusSeconds(3600));
        assertTrue(untimed.isAfter(future));
        assertTrue(future.isBefore(untimed));
        assertTrue(untimed.compareTo(future) > 0);
        assertEquals(0, untimed.compareTo(new Sample(Value.of(2))));
    }

    @Test
    void newestSamplePrefersSampleWithoutTimestamp() {
        SampleTree tree = fiveSamples();
        tree.append(new Sample(Value.of(9)));
        tree.append(new Sample(Value.of(6), Instant.now().plusSeconds(3600)));
        assertEquals(Value.of(9), tree.newestValue());
    }

    @Test
    void samplesWithoutTimestampAreNotIncludedBeforeAnyEnd() {
        SampleTree tree = fiveSamples();
        tree.append(new Sample(Value.of(9)));
        assertEquals(List.of(5L, 4L), values(tree.samples(null, Instant.now().plusSeconds(3600), 2L)));
        assertEquals(List.of(9L), values(tree.samples(t(50), null, null)));
    }

    // MARK: Depth (Messages.md "Depth")

    /** Tree a -> b -> c, with a sample on each level */
    private static SampleTree threeLevels() {
        SampleTree root = new SampleTree(Value.of(0), t(1));
        SampleTree b = root.createChild("b");
        b.add(Value.of(1), t(1));
        SampleTree c = b.createChild("c");
        c.add(Value.of(2), t(1));
        return root;
    }

    @Test
    void treeDepthZeroOnlyReturnsNode() {
        SampleTree result = threeLevels().tree(null, null, 0L, null);
        assertEquals(1, result.samples().size());
        assertFalse(result.hasChildren());
    }

    @Test
    void treeDepthOneReturnsOneLevel() {
        SampleTree result = threeLevels().tree(null, null, 1L, null);
        SampleTree b = result.getChild("b");
        assertNotNull(b);
        assertFalse(b.hasChildren());
    }

    @Test
    void treeWithoutDepthReturnsAll() {
        assertEquals(3, threeLevels().tree(null, null, null, null).numberOfNodesWithSamples());
    }

    @Test
    void treeNegativeDepthIsTreatedAsZero() {
        SampleTree result = threeLevels().tree(null, null, -1L, null);
        assertFalse(result.hasChildren());
    }

    @Test
    void deleteDepthZeroOnlyDeletesNode() {
        SampleTree tree = threeLevels();
        tree.delete(null, null, 0L);
        assertTrue(tree.samples().isEmpty());
        assertEquals(2, tree.numberOfNodesWithSamples());
    }

    @Test
    void deleteDepthOneDeletesOneLevel() {
        SampleTree tree = threeLevels();
        tree.delete(null, null, 1L);
        assertEquals(1, tree.numberOfNodesWithSamples());
        assertFalse(tree.getChild("b").getChild("c").samples().isEmpty());
    }

    @Test
    void deleteNegativeDepthIsTreatedAsZero() {
        SampleTree tree = threeLevels();
        tree.delete(null, null, -5L);
        assertEquals(2, tree.numberOfNodesWithSamples());
    }

    @Test
    void deleteWithoutDepthDeletesAll() {
        SampleTree tree = threeLevels();
        tree.delete(null, null, null);
        assertEquals(0, tree.numberOfNodesWithSamples());
    }

    // MARK: Deletion intervals

    @Test
    void deleteIntervalStartExclusiveEndInclusive() {
        SampleTree tree = fiveSamples();
        tree.deleteSamples(t(10), t(30));
        assertEquals(List.of(1L, 4L, 5L), values(tree.samples()));
    }

    @Test
    void deleteReversedInterval() {
        SampleTree tree = fiveSamples();
        tree.deleteSamples(t(40), t(20));
        // end <= t < time
        assertEquals(List.of(1L, 4L, 5L), values(tree.samples()));
    }

    @Test
    void deleteEqualBoundsDeletesNothing() {
        SampleTree tree = fiveSamples();
        tree.deleteSamples(t(30), t(30));
        assertEquals(5, tree.samples().size());
    }
}
