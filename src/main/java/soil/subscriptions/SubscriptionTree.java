package soil.subscriptions;

import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;

/**
 * A class to manage a single subscription.
 * <br>
 * Data is organized in a tree of nodes, each storing inclusions and exclusions.
 */
public final class SubscriptionTree {

    /** The nodes below this node, indexed by their name */
    private final Map<String, SubscriptionTree> children = new HashMap<>();

    /** The inclusion rules for this node, sorted ascending (null = full subtree) */
    private final List<Long> inclusions = new ArrayList<>();

    /** The exclusion rules for this node, sorted ascending (null = full subtree) */
    private final List<Long> exclusions = new ArrayList<>();

    /**
     Create a new subscription tree
     */
    public SubscriptionTree() {}

    // MARK: Properties

    /**
     * Indicate if any rules are present
     * @return true, if at least one rule is stored at the root of this tree
     */
    public boolean hasRules() {
        return !inclusions.isEmpty() || !exclusions.isEmpty();
    }

    /**
     * The number of rules at this node
     * @return The sum of inclusions and exclusions at the root
     */
    public int numberOfRules() {
        return inclusions.size() + exclusions.size();
    }

    /**
     * The total number of rules for all nodes in this tree
     * @return The number of inclusions and exclusions in the full tree
     */
    public int totalNumberOfRules() {
        int total = numberOfRules();
        for (SubscriptionTree child : children.values()) {
            total += child.totalNumberOfRules();
        }
        return total;
    }

    /**
     * Indicate if there is any rule registered for the subscription
     * @return `true`, if one or more subscription rules exist for the id
     */
    public boolean hasSubscriptionRulesInTree() {
        if (hasRules()) return true;
        for (SubscriptionTree child : children.values()) {
            if (child.hasSubscriptionRulesInTree()) {
                return true;
            }
        }
        return false;
    }

    /**
     Indicate if the node does not contain a subscription or children
     - Note: This function does not check if child nodes are empty
     @return true, if there are no rules and no children
     */
    public boolean isEmpty() {
        return !hasRules() && children.isEmpty();
    }

    /**
     * The total number of nodes contained in this tree
     * @return The total number of nodes in this tree, including the root
     */
    public int numberOfNodes() {
        int total = 1; // count self
        for (SubscriptionTree child : children.values()) {
            total += child.numberOfNodes();
        }
        return total;
    }

    // MARK: Root Interface

    /**
     * Add an inclusion rule for a path
     * @param path The path of the node
     * @param depth The number of levels to include
     */
    public void include(Path path, Long depth) {
        findOrCreateNode(path).include(depth);
    }

    /**
     * Add an exclusion rule for a path
     * @param path The path of the node
     * @param depth The number of levels to exclude
     */
    public void exclude(Path path, Long depth) {
        findOrCreateNode(path).exclude(depth);
    }

    /**
     * Delete rules at a path
     * @param path The path at which to delete rules
     * @param depth The number of levels below that path to delete as well
     */
    public void deleteRulesAt(Path path, Long depth) {
        List<SubscriptionTree> nodes = existingNodes(path);
        if (nodes.size() != path.size() + 1) {
            return; // node doesn't exist
        }

        SubscriptionTree node = nodes.get(path.size());
        node.deleteRules(depth);

        // Remove empty nodes up to root
        for (int i = path.size() - 1; i >= 0 && node.isEmpty(); i--) {
            SubscriptionTree parent = nodes.get(i);
            parent.children.remove(path.get(i));
            node = parent;
        }
    }

    /**
     * Delete all rules in the tree
     */
    public void deleteAllRules() {
        deleteRules(null);
    }

    // MARK: Subscription Modifications

    /**
     * Add an include rule for this node
     * @param depth The number of levels below this node to include
     */
    public void include(Long depth) {
        if (!inclusions.contains(depth)) {
            exclusions.remove(depth);
            insertIntoSorted(inclusions, depth);
        }
    }

    /**
     * Add an exclude rule for this node
     * @param depth The number of levels below this node to exclude
     */
    public void exclude(Long depth) {
        if (!exclusions.contains(depth)) {
            inclusions.remove(depth);
            insertIntoSorted(exclusions, depth);
        }
    }

    /**
     * Delete all rules at this node
     * @param depth The number of levels below this node to delete as well
     */
    public void deleteRules(Long depth) {
        inclusions.clear();
        exclusions.clear();
        if (depth != null && depth == 0) {
            return;
        }

        Long newDepth = depth != null ? depth - 1 : null;
        children.entrySet().removeIf(entry -> {
            SubscriptionTree child = entry.getValue();
            child.deleteRules(newDepth);
            return child.isEmpty();
        });
    }

    // MARK: Subscription Queries

    /**
     Use the subscription rules to remove all excluded parts of a tree.
     @param tree The original tree to strip
     @param path The path of the tree in relation to the subscription tree
     @return The reduced tree, if any inclusion rules match.
     */
    public @Nullable SampleTree reduce(SampleTree tree, Path path) {
        List<SubscriptionTree> nodes = allNodes(path);
        return nodes.getLast().reduce(tree, nodes);
    }

    /**
     Get all nodes along a path, including dummy nodes if needed

     @param path The path for which to collect the nodes
     @apiNote A single dummy node is added multiple times if needed,
              so the nodes must not be modified while used.
     */
    private List<SubscriptionTree> allNodes(Path path) {
        List<SubscriptionTree> nodes = existingNodes(path);
        // We always include the root node, so we expect one more node than
        // the number of path elements
        final int missingCount = path.size() + 1 - nodes.size();
        if (missingCount == 0) {
            return nodes;
        }
        nodes.addAll(Collections.nCopies(missingCount, new SubscriptionTree()));
        return nodes;
    }

    /**
     Use the subscriptions to remove all excluded parts of a tree.
     @param tree The original tree to strip
     @return The reduced tree, if any samples or children remain after reduction.

     The samples of the tree root are included in the result,
     if either the current node as a suitable rule, or if a parent node matches.
     The children are included if their subscriptions match, which also consider the rules of this node.
     */
    public @Nullable SampleTree reduce(@NotNull SampleTree tree) {
        return reduce(tree, Collections.emptyList());
    }

    /**
     Use the subscriptions to remove all excluded parts of a tree.
     @param tree The original tree to strip
     @param parents The nodes above this node in the subscription tree.
     @return The reduced tree, if any samples or children remain after reduction.

     The samples of the tree root are included in the result,
     if either the current node as a suitable rule, or if a parent node matches.
     The children are included if their subscriptions match, which also consider the rules of this node.
     */
    public @Nullable SampleTree reduce(@NotNull SampleTree tree, List<SubscriptionTree> parents) {
        // Precompute child information
        boolean childrenAreSubscribed = isSubscribed(parents, 1);
        List<SubscriptionTree> childParents = new ArrayList<>(parents);
        childParents.add(this);

        Map<String, SampleTree> reduced = new HashMap<>();
        tree.children().forEach((name, child) -> {
            SubscriptionTree childSubscriptions = children.get(name);
            if (childSubscriptions == null) {
                // No rules for child, so use only the ones of the current node
                if (childrenAreSubscribed) {
                    reduced.put(name, child);
                }
                return;
            }
            SampleTree reducedChild = childSubscriptions.reduce(child, childParents);
            if (reducedChild == null) {
                return;
            }
            reduced.put(name, reducedChild);
        });

        List<Sample> samples = isSubscribed(parents, 0) ? tree.samples() : Collections.emptyList();
        if (samples.isEmpty() && reduced.isEmpty()) {
            return null;
        }

        return new SampleTree(samples, reduced);
    }

    /**
     Check if the current node or parent nodes have a matching subscription for a given depth below this node.
     @param parentNodes The nodes above this node in the subscription tree.
     @param depth The depth below this node to check
     @return `true`, if the depth is included in the subscription

     If no applicable rule exists for the current node, then the parent node is checked.
     This process repeats until the tree root is reached.
     */
    private boolean isSubscribed(List<SubscriptionTree> parentNodes, int depth) {
        Boolean isIncl = isIncluded(depth);
        if (isIncl != null) {
            return isIncl;
        }
        if (parentNodes.isEmpty()) {
            // No parent nodes, so not included
            return false;
        }
        SubscriptionTree parent = parentNodes.getLast();
        return parent.isSubscribed(parentNodes.subList(0, parentNodes.size() - 1), depth + 1);
    }

    /**
     * Check if a specific path is covered by the subscription rules
     * @param path The path of interest
     * @return true, if the subscription rules cover this path
     */
    public boolean isSubscribed(Path path) {
        List<SubscriptionTree> nodes = existingNodes(path);
        for (int level = nodes.size() - 1; level >= 0; level -= 1) {
            SubscriptionTree node = nodes.get(level);
            int relativeDepth = path.size() - level;
            Boolean included = node.isIncluded(relativeDepth);
            if (included != null) {
                return included;
            }
        }
        return false;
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

    private Boolean isIncluded(int depth) {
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

    // MARK: Tree Helpers

    private SubscriptionTree findOrCreateNode(Path path) {
        SubscriptionTree node = this;
        for (String component : path.getComponents()) {
            node = node.children.computeIfAbsent(component, k -> new SubscriptionTree());
        }
        return node;
    }

    private List<SubscriptionTree> existingNodes(Path path) {
        List<SubscriptionTree> nodes = new ArrayList<>();
        SubscriptionTree node = this;
        nodes.add(node);
        for (String component : path.getComponents()) {
            node = node.children.get(component);
            if (node == null) {
                break;
            }
            nodes.add(node);
        }
        return nodes;
    }

    // MARK: Utilities

    private void insertIntoSorted(List<Long> list, Long value) {
        if (value == null) {
            list.addFirst(null); // treat null as smallest
            return;
        }
        int index = 0;
        while (index < list.size()) {
            Long current = list.get(index);
            if (current == null || current > value) {
                break;
            }
            index++;
        }
        list.add(index, value);
    }

    @Override
    public String toString() {
        return "Tree(" + numberOfNodes() + " nodes, " + totalNumberOfRules() + " rules)";
    }

    /**
     * Describe the full content of the tree
     * @return A string with the description
     */
    public String fullDescription() {
        StringBuilder builder = new StringBuilder();
        describe(builder, "");
        return builder.toString();
    }

    /**
     * Describe the contents of the tree
     * @param builder The string builder to store the description
     * @param indent The current indent of the tree
     */
    private void describe(StringBuilder builder, String indent) {
        String newIndent = indent + "  ";
        if (hasRules()) {
            builder.append(indent);
            builder.append("rules: \n");
            if (!inclusions.isEmpty()) {
                builder.append(newIndent);
                builder.append("+ ");
                builder.append(inclusions);
            }
            if (!exclusions.isEmpty()) {
                for (Long depth : exclusions) {
                    builder.append(newIndent);
                    builder.append("- ");
                    builder.append(exclusions);
                }
            }
        }
        if (!children.isEmpty()) {
            builder.append(indent);
            builder.append("children:\n");
            List<String> sortedKeys = new ArrayList<>(children.keySet());
            Collections.sort(sortedKeys);
            String childIndent = newIndent + "  ";
            for (String name : sortedKeys) {
                builder.append(newIndent);
                builder.append(name);
                SubscriptionTree child = children.get(name);
                child.describe(builder, childIndent);
            }
        }
    }

    /**
     * Create a child with a name
     * @param name The name of the child
     * @return The created child, added to the tree
     */
    public SubscriptionTree createChild(String name) {
        SubscriptionTree child = new SubscriptionTree();
        children.put(name, child);
        return child;
    }
}
