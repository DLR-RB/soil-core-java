package soil.subscriptions;

import java.util.*;

/**
 * An object storing inclusion and exclusion rules for a tree node.
 */
public class SubscriptionRules {

    /** The inclusion rules for this node, sorted ascending (null = full subtree, treated as smallest) */
    private final List<Long> inclusions = new ArrayList<>();

    /** The exclusion rules for this node, sorted ascending (null = full subtree, treated as smallest) */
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
     * @return true, if the given depth is included
     */
    public Boolean isIncluded(int depth) {
        Optional<Optional<Long>> inclusion = findDepthInList(inclusions, depth);
        if (inclusion.isEmpty()) {
            if (exclusions.stream().anyMatch(d -> d == null || d >= depth)) {
                return false;
            }
            // No inclusion or exclusion found
            return null;
        }
        Optional<Optional<Long>> exclusion = findDepthInList(exclusions, depth);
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

    static Optional<Optional<Long>> findDepthInList(List<Long> list, int depth) {
        for (Long element : list) {
            if (element == null) {
                return Optional.of(Optional.empty());
            }
            if (element >= depth) {
                return Optional.of(Optional.of(element));
            }
        }
        return Optional.empty();
    }

    private static void insertIntoSorted(List<Long> list, Long value) {
        if (value == null) {
            list.addFirst(null); // treat null as smallest
            return;
        }
        int index = 0;
        while (index < list.size()) {
            Long current = list.get(index);
            if (Objects.equals(current, value)) {
                return; // Prevent duplicates
            }
            if (current == null || current > value) {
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
