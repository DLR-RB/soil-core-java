package de.dlr.soil.subscriptions;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

public class SubscriptionRulesTests {

    @Test
    void testDuplicateRules() {
        SubscriptionRules rules = new SubscriptionRules();
        rules.include(1L);
        rules.include(null);
        assertEquals(2, rules.numberOfRules());

        rules.include(1L);
        rules.include(null);
        assertEquals(2, rules.numberOfRules());
    }

    @Test
    void testFindInList() {
        List<Long> list = new ArrayList<>();
        list.add(1L);
        list.add(null);

        Optional<Optional<Long>> largerZero = SubscriptionRules.findSmallestApplicableDepthInList(list, 0);
        assert (largerZero.isPresent());
        Optional<Long> largerZeroValue = largerZero.get();
        assert (largerZeroValue.isPresent());
        assertEquals(1L, largerZeroValue.get());

        Optional<Optional<Long>> largerOne = SubscriptionRules.findSmallestApplicableDepthInList(list, 2);
        assert (largerOne.isPresent());
        Optional<Long> largerOneValue = largerOne.get();
        assert (largerOneValue.isEmpty());
    }
}