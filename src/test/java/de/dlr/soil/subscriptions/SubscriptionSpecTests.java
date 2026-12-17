package de.dlr.soil.subscriptions;

import java.util.stream.IntStream;
import de.dlr.soil.storage.InMemoryStorage;
import org.junit.jupiter.api.Test;
import de.dlr.soil.data.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the rules described in Subscriptions.md and Messages.md ("Subscriptions").
 */
class SubscriptionSpecTests {

    private static Path p(String dotted) {
        if (dotted.isEmpty()) {
            return Path.of();
        }
        return Path.of(dotted.split("\\."));
    }

    // MARK: Inclusions / exclusions

    @Test
    void inclusionCoversSubtree() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a.b"), null);
        assertTrue(tree.isSubscribed(p("a.b")));
        assertTrue(tree.isSubscribed(p("a.b.c")));
        assertTrue(tree.isSubscribed(p("a.b.e.f")));
        assertFalse(tree.isSubscribed(p("a")));
        assertFalse(tree.isSubscribed(p("a.c")));
        assertFalse(tree.isSubscribed(p("a.c.b")));
    }

    @Test
    void exclusionInsideInclusion() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), null);
        tree.exclude(p("a.b"), null);
        assertTrue(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.c")));
        assertFalse(tree.isSubscribed(p("a.b")));
        assertFalse(tree.isSubscribed(p("a.b.c")));
    }

    // MARK: Depth

    @Test
    void inclusionWithDepthOne() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), 1L);
        assertTrue(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.b")));
        assertTrue(tree.isSubscribed(p("a.c")));
        assertFalse(tree.isSubscribed(p("a.b.c")));
    }

    @Test
    void inclusionWithDepthZero() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), 0L);
        assertTrue(tree.isSubscribed(p("a")));
        assertFalse(tree.isSubscribed(p("a.b")));
    }

    @Test
    void negativeDepthIsTreatedAsZero() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), -3L);
        assertTrue(tree.isSubscribed(p("a")));
        assertFalse(tree.isSubscribed(p("a.b")));
    }

    // MARK: Composition

    @Test
    void lowerLevelRulesOverrideHigherLevel() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.exclude(p("a"), null);
        tree.include(p("a.b"), null);
        assertFalse(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.b.c")));
    }

    @Test
    void shallowerDepthOverridesHigherDepth() {
        // "an inclusion of a.b with depth = 1 overrides an exclusion with depth = 2,
        //  so a.b.c is included, but a.b.c.d is excluded"
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a.b"), 1L);
        tree.exclude(p("a.b"), 2L);
        assertTrue(tree.isSubscribed(p("a.b")));
        assertTrue(tree.isSubscribed(p("a.b.c")));
        assertFalse(tree.isSubscribed(p("a.b.c.d")));
    }

    @Test
    void shallowerDepthOverridesIndependentOfOrder() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.exclude(p("a.b"), 2L);
        tree.include(p("a.b"), 1L);
        assertTrue(tree.isSubscribed(p("a.b.c")));
        assertFalse(tree.isSubscribed(p("a.b.c.d")));
    }

    @Test
    void smallestApplicableRuleWinsWithMultipleRules() {
        // Inclusions at depth 3 and 5, exclusion at depth 4:
        // levels 0..3 included (incl 3 is the smallest applicable), level 4 excluded, level 5 included
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), 5L);
        tree.include(p("a"), 3L);
        tree.exclude(p("a"), 4L);
        assertTrue(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.1.2")));
        assertTrue(tree.isSubscribed(p("a.1.2.3")));
        assertFalse(tree.isSubscribed(p("a.1.2.3.4")));
        assertTrue(tree.isSubscribed(p("a.1.2.3.4.5")));
        assertFalse(tree.isSubscribed(p("a.1.2.3.4.5.6")));
    }

    @Test
    void fullInclusionWithLimitedExclusion() {
        // "Multiple inclusions and exclusions can exist for the same path
        //  (e.g. including to all of a, but excluding a with depth = 1)"
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), null);
        tree.exclude(p("a"), 1L);
        assertFalse(tree.isSubscribed(p("a")));
        assertFalse(tree.isSubscribed(p("a.b")));
        assertTrue(tree.isSubscribed(p("a.b.c")));
    }

    @Test
    void fullExclusionWithLimitedInclusion() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), 1L);
        tree.exclude(p("a"), null);
        assertTrue(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.b")));
        assertFalse(tree.isSubscribed(p("a.b.c")));
    }

    @Test
    void laterRuleReplacesEarlierRuleForSamePathAndDepth() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a.b"), null);
        tree.exclude(p("a.b"), null);
        assertFalse(tree.isSubscribed(p("a.b")));
        assertEquals(1, tree.totalNumberOfRules());

        tree.include(p("a.b"), null);
        assertTrue(tree.isSubscribed(p("a.b")));
        assertEquals(1, tree.totalNumberOfRules());

        tree.exclude(p("a.b"), 2L);
        tree.include(p("a.b"), 2L);
        assertTrue(tree.isSubscribed(p("a.b.c.d")));
        assertEquals(2, tree.totalNumberOfRules());
    }

    // MARK: Rule deletion

    @Test
    void deleteRulesWithDepthZeroOnlyAffectsNode() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), null);
        tree.include(p("a.b"), null);
        tree.deleteRulesAt(p("a"), 0L);
        assertFalse(tree.isSubscribed(p("a")));
        assertTrue(tree.isSubscribed(p("a.b")));
    }

    @Test
    void deleteRulesWithDepthOne() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), null);
        tree.include(p("a.b"), null);
        tree.include(p("a.b.c"), null);
        tree.deleteRulesAt(p("a"), 1L);
        assertEquals(1, tree.totalNumberOfRules());
        assertTrue(tree.isSubscribed(p("a.b.c")));
    }

    @Test
    void deleteRulesWithoutDepthRemovesSubtree() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("x"), null);
        tree.include(p("a"), null);
        tree.exclude(p("a.b.c"), null);
        tree.deleteRulesAt(p("a"), null);
        assertEquals(1, tree.totalNumberOfRules());
        assertTrue(tree.isSubscribed(p("x")));
    }

    @Test
    void deleteRulesNegativeDepthIsTreatedAsZero() {
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p("a"), null);
        tree.include(p("a.b"), null);
        tree.deleteRulesAt(p("a"), -1L);
        assertEquals(1, tree.totalNumberOfRules());
    }

    @Test
    void deleteAtRootWithoutDepthRemovesSubscription() {
        // "To completely remove a subscription, issue a request with an empty path (the root path) and no depth."
        SubscriptionTree tree = new SubscriptionTree();
        tree.include(p(""), null);
        tree.include(p("a"), 2L);
        tree.exclude(p("a.b.c"), null);
        tree.deleteRulesAt(p(""), null);
        assertEquals(0, tree.totalNumberOfRules());
        assertEquals(1, tree.numberOfNodes());
        assertFalse(tree.isSubscribed(p("a")));
    }

    // MARK: Rules at a single node

    @Test
    void rulesWithNullAndLimitedDepth() {
        SubscriptionRules rules = new SubscriptionRules();
        rules.include(null);
        rules.exclude(2L);
        assertEquals(Boolean.FALSE, rules.isIncluded());
        assertEquals(Boolean.FALSE, rules.isIncluded(2));
        assertEquals(Boolean.TRUE, rules.isIncluded(3));

        rules = new SubscriptionRules();
        rules.include(3L);
        rules.exclude(null);
        assertEquals(Boolean.TRUE, rules.isIncluded());
        assertEquals(Boolean.TRUE, rules.isIncluded(3));
        assertEquals(Boolean.FALSE, rules.isIncluded(4));
    }

    @Test
    void largestInclusion() {
        SubscriptionRules rules = new SubscriptionRules();
        assertEquals(-1L, rules.largestInclusion());
        rules.include(2L);
        rules.include(5L);
        assertEquals(5L, rules.largestInclusion());
        rules.include(null);
        assertNull(rules.largestInclusion());
    }

    @Test
    void noRulesIsUndefined() {
        SubscriptionRules rules = new SubscriptionRules();
        assertNull(rules.isIncluded());
        assertNull(rules.isIncluded(3));
        rules.include(1L);
        assertNull(rules.isIncluded(2));
    }

    @Test
    void testRulesCanBeAddedConcurrently() {
        InMemoryStorage storage = new InMemoryStorage();
        for (int run = 0; run < 20; run++) {
            StorageSubscription subscription = new StorageSubscription(storage);
            IntStream.range(0, 2000).parallel()
                    .forEach(i -> subscription.subscribe(Path.of("node" + i), null).join());
            long missing = IntStream.range(0, 2000)
                    .filter(i -> !subscription.isSubscribed(Path.of("node" + i)))
                    .count();
            assertEquals(0, missing);
        }
        storage.shutdown();
    }
}
