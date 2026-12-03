package de.dlr.soil.subscriptions;

import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * An object storing inclusion and exclusion rules for a tree node.
 */
public class SubscriptionRules {

    /** The inclusion rules for this node, sorted ascending (null = full subtree, treated as largest, at the end) */
    private final List<Long> inclusions = new ArrayList<>();

    /** The exclusion rules for this node, sorted ascending (null = full subtree, treated as largest, at the end) */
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
        return inclusions.getLast();
    }

    // MARK: Rule changes

    /**
     * Add an include rule
     * @param depth The number of levels to include
     */
    public void include(@Nullable Long depth) {
        depth = clamped(depth);
        if (!inclusions.contains(depth)) {
            exclusions.remove(depth);
            insertIntoSorted(inclusions, depth);
        }
    }

    /**
     * Add an exclude rule
     * @param depth The number of levels to exclude
     */
    public void exclude(@Nullable Long depth) {
        depth = clamped(depth);
        if (!exclusions.contains(depth)) {
            inclusions.remove(depth);
            insertIntoSorted(exclusions, depth);
        }
    }

    /**
     * Check if a given depth is included based on the stored rules.
     * <br>
     * The smallest rule that applies to the depth (i.e. with a rule depth larger or equal to the depth) wins,
     * since shallower depths override higher depths.
     * @param depth The depth to check
     * @return true, if the given depth is included, null if no rules apply
     */
    public @Nullable Boolean isIncluded(int depth) {
        Optional<Optional<Long>> inclusion = findSmallestApplicableDepthInList(inclusions, depth);
        Optional<Optional<Long>> exclusion = findSmallestApplicableDepthInList(exclusions, depth);
        if (inclusion.isEmpty()) {
            return exclusion.isEmpty() ? null : false;
        }
        if (exclusion.isEmpty()) {
            return true;
        }
        Optional<Long> inclusionDepth = inclusion.get();
        Optional<Long> exclusionDepth = exclusion.get();
        if (inclusionDepth.isEmpty()) {
            // Infinite inclusion is overridden by any (finite) exclusion.
            // Both can't be infinite, since a rule replaces the opposite rule with the same depth
            return false;
        }
        // A finite inclusion is smaller than an infinite exclusion
        return exclusionDepth.map(d -> inclusionDepth.get() < d).orElse(true);
    }

    /**
     * Check if the node itself is included in the subscriptions.
     * <br>
     * All rules apply to the node itself, so the smallest inclusion and smallest exclusion decide.
     *
     * @return true, if the node is included, null, if no rules are present
     */
    public @Nullable Boolean isIncluded() {
        return isIncluded(0);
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

    /**
     * Find the smallest rule depth that applies to a given depth
     * @param list The rules, sorted ascending with null (infinite depth) at the end
     * @param depth The depth to check
     * @return Empty, if no rule applies; an empty inner optional for infinite depth; otherwise the rule depth
     */
    static Optional<Optional<Long>> findSmallestApplicableDepthInList(List<Long> list, int depth) {
        for (Long element : list) {
            if (element == null) {
                // Null is largest (and last)
                return Optional.of(Optional.empty());
            }
            // First element larger than or equal to depth is the smallest applicable one
            if (element >= depth) {
                return Optional.of(Optional.of(element));
            }
        }
        return Optional.empty();
    }

    /**
     * Insert a value into the sorted list
     * @param list The list, sorted ascending (null appears last)
     * @param value The value to insert
     */
    private static void insertIntoSorted(List<Long> list, @Nullable Long value) {
        int index = 0;
        while (index < list.size()) {
            Long current = list.get(index);
            if (Objects.equals(current, value)) {
                return; // Prevent duplicates
            }
            if (current == null || (value != null && value < current)) {
                break;
            }
            index++;
        }
        list.add(index, value);
    }

    /**
     * Negative depths are treated as zero
     */
    private static @Nullable Long clamped(@Nullable Long depth) {
        if (depth != null && depth < 0) {
            return 0L;
        }
        return depth;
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
