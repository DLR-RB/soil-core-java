package soil.subscriptions;

import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * An object storing inclusion and exclusion rules for a tree node.
 */
public class SubscriptionRules {

    /** The inclusion rules for this node, sorted descending (null = full subtree, treated as largest) */
    private final List<Long> inclusions = new ArrayList<>();

    /** The exclusion rules for this node, sorted descending (null = full subtree, treated as largest) */
    private final List<Long> exclusions = new ArrayList<>();

    /**
     * Create an empty rule set
     */
    public SubscriptionRules() {

    }

    // MARK: Properties

    /**
     * Indicate if any rules are present
     * @return true, if at least one rule is stored
     */
    public boolean hasRules() {
        return !inclusions.isEmpty() || !exclusions.isEmpty();
    }

    /**
     * Indicate if there are no rules present
     * @return true, if neither inclusion nor exclusion rules exist
     */
    public boolean isEmpty() {
        return inclusions.isEmpty() && exclusions.isEmpty();
    }

    /**
     * The number of rules
     * @return The sum of inclusions and exclusions
     */
    public int numberOfRules() {
        return inclusions.size() + exclusions.size();
    }

    /**
     * Indicate if the inclusion rules are not empty.
     * @return true, if at least one inclusion rule exists
     */
    public boolean hasInclusions() {
        return !inclusions.isEmpty();
    }

    /**
     * Indicate if the exclusion rules are not empty.
     * @return true, if at least one exclusion rule exists
     */
    public boolean hasExclusions() {
        return !exclusions.isEmpty();
    }

    /**
     * Get the largest inclusion depth at this node.
     * Use hasInclusions() first to check if inclusions are present
     * @return The largest inclusion (may be null), or -1 if no inclusions exist
     */
    public Long largestInclusion() {
        if (inclusions.isEmpty()) {
            return -1L;
        }
        return inclusions.getFirst();
    }

    // MARK: Rule changes

    /**
     * Add an include rule
     * @param depth The number of levels to include
     */
    public void include(Long depth) {
        if (!inclusions.contains(depth)) {
            exclusions.remove(depth);
            insertIntoSorted(inclusions, depth);
        }
    }

    /**
     * Add an exclude rule
     * @param depth The number of levels to exclude
     */
    public void exclude(Long depth) {
        if (!exclusions.contains(depth)) {
            inclusions.remove(depth);
            insertIntoSorted(exclusions, depth);
        }
    }

    /**
     * Check if a given depth is included based on the stored rules
     * @param depth The depth to check
     * @return true, if the given depth is included, null if no rules apply
     */
    public @Nullable Boolean isIncluded(int depth) {
        if (depth == 0) {
            return isIncluded();
        }
        // We need to find the smallest rule at this node that still applies
        Optional<Optional<Long>> inclusion = findSmallestApplicableDepthInList(inclusions, depth);
        if (inclusion.isEmpty()) {
            if (exclusions.stream().anyMatch(d -> d == null || d >= depth)) {
                return false;
            }
            // No inclusion or exclusion found
            return null;
        }
        Optional<Optional<Long>> exclusion = findSmallestApplicableDepthInList(exclusions, depth);
        if (exclusion.isEmpty()) {
            return true; // No exclusion found, so included
        }
        Optional<Long> inclusionValue = inclusion.get();
        if (inclusionValue.isEmpty()) {
            return false; // Infinite inclusion is overwritten by any exclusion
        }
        Optional<Long> exclusionValue = exclusion.get();
        // Any non-infinite inclusion is smaller than an infinite exclusion
        return exclusionValue.map(aLong -> inclusionValue.get() < aLong).orElse(true);
    }

    /**
     * Check if the node is included in the subscriptions.
     * <br>
     * To check if the node is included, it is sufficient to check
     * the smallest inclusion and smallest exclusion, and use the smaller one.
     *
     * @return true, if the node is included, null, if no rules are present
     */
    public @Nullable Boolean isIncluded() {
        if (inclusions.isEmpty()) {
            if (exclusions.isEmpty()) {
                return null;
            }
            // As long as there is an exclusion rule, no matter what depth
            // then the node is excluded
            return false;
        }
        if (exclusions.isEmpty()) {
            // As long as there is an inclusion rule, no matter what depth,
            // then the node is included
            return true;
        }
        // When both rule types are present, then the smaller one wins
        long include = inclusions.getLast();
        long exclude = exclusions.getLast();
        return (include <= exclude);
    }

    /**
     * Merge another set of rules into this set
     * @param other The rules to merge
     */
    public void merge(SubscriptionRules other) {
        for (Long inclusion : other.inclusions) {
            insertIntoSorted(inclusions, inclusion);
        }
        for (Long exclusion : other.exclusions) {
            insertIntoSorted(exclusions, exclusion);
        }
    }

    /**
     * Delete all subscription rules
     */
    public void deleteAllRules() {
        inclusions.clear();
        exclusions.clear();
    }

    static Optional<Optional<Long>> findSmallestApplicableDepthInList(List<Long> list, int depth) {
        for (Long element : list) {
            if (element == null) {
                // Null is largest, so return
                return Optional.of(Optional.empty());
            }
            // First element larger than depth is returned
            if (element >= depth) {
                return Optional.of(Optional.of(element));
            }
        }
        return Optional.empty();
    }

    /**
     * Insert a value into the sorted list
     * @param list The list, sorted descending (null appears first)
     * @param value The value to insert
     */
    private static void insertIntoSorted(List<Long> list, Long value) {
        if (value == null) {
            // Only add null if it doesn't exist yet
            if (list.isEmpty() || list.getFirst() != null) {
                list.addFirst(null); // treat null as largest, add at the front of the list
            }
            return;
        }
        int index = 0;
        while (index < list.size()) {
            Long current = list.get(index);
            if (Objects.equals(current, value)) {
                return; // Prevent duplicates
            }
            if (current == null || current < value) {
                break;
            }
            index++;
        }
        list.add(index, value);
    }


    // MARK: Object interface

    @Override
    public String toString() {
        StringJoiner joiner = new StringJoiner(", ");
        for (Long depth : inclusions) {
            joiner.add("+" + depth);
        }
        for (Long depth : exclusions) {
            joiner.add("-" + depth);
        }
        return joiner.toString();
    }
}
