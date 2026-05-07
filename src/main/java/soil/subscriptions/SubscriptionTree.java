package soil.subscriptions;

import java.util.*;

import org.jetbrains.annotations.Nullable;

import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;

/**
 * A class to manage a single subscription.
 *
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

    /** Indicate if any rules are present */
    public boolean hasRules() {
        return !inclusions.isEmpty() || !exclusions.isEmpty();
    }

    /** The number of rules at this node */
    public int numberOfRules() {
        return inclusions.size() + exclusions.size();
    }

    /** The total number of rules for all nodes in this tree */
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
     */
    public boolean isEmpty() {
        return !hasRules() && children.isEmpty();
    }

    /** The total number of nodes contained in this tree */
    public int numberOfNodes() {
        int total = 1; // count self
        for (SubscriptionTree child : children.values()) {
            total += child.numberOfNodes();
        }
        return total;
    }

    // MARK: Root Interface

    public void include(Path path, Long depth) {
        findOrCreateNode(path).include(depth);
    }

    public void exclude(Path path, Long depth) {
        findOrCreateNode(path).exclude(depth);
    }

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

    public void deleteAllRules() {
        deleteRulesAt(new Path(), null);
    }

    // MARK: Subscription Modifications

    public void include(Long depth) {
        if (!inclusions.contains(depth)) {
            exclusions.remove(depth);
            insertIntoSorted(inclusions, depth);
        }
    }

    public void exclude(Long depth) {
        if (!exclusions.contains(depth)) {
            inclusions.remove(depth);
            insertIntoSorted(exclusions, depth);
        }
    }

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
     @param parents The nodes above this node in the subscription tree.
     @return The reduced tree, if any samples or children remain after reduction.

     The samples of the tree root are included in the result,
     if either the current node as a suitable rule, or if a parent node matches.
     The children are included if their subscriptions match, which also consider the rules of this node.
     */
    public @Nullable SampleTree reduce(SampleTree tree) {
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
    public @Nullable SampleTree reduce(SampleTree tree, List<SubscriptionTree> parents) {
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
            return isIncl.booleanValue();
        }
        if (parentNodes.isEmpty()) {
            // No parent nodes, so not included
            return false;
        }
        SubscriptionTree parent = parentNodes.getLast();
        return parent.isSubscribed(parentNodes.subList(0, parentNodes.size() - 1), depth + 1);
    }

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
        if (inclusionValue == null) {
            return false; // Infinite inclusion is overwritten by any exclusion
        }
        Optional<Long> exclusionValue = exclusion.get();
        if (exclusionValue == null) {
            return true; // Any non-infinite inclusion is smaller than an infinite exclusion
        }
        return inclusionValue.get().longValue() < exclusionValue.get().longValue();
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
            list.add(0, null); // treat null as smallest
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

    public List<String> described(String indent) {
        List<String> lines = new ArrayList<>();
        if (hasRules()) {
            lines.add("rules");
            for (Long depth : inclusions) {
                lines.add("- include(" + (depth == null ? "null" : depth) + ")");
            }
            for (Long depth : exclusions) {
                lines.add("- exclude(" + (depth == null ? "null" : depth) + ")");
            }
        }
        if (!children.isEmpty()) {
            lines.add("children");
            List<String> sortedKeys = new ArrayList<>(children.keySet());
            Collections.sort(sortedKeys);
            for (String key : sortedKeys) {
                SubscriptionTree child = children.get(key);
                lines.add(indent + key);
                lines.addAll(child.described(indent + indent));
            }
        }
        return lines;
    }

    public SubscriptionTree createChild(String name) {
        SubscriptionTree child = new SubscriptionTree();
        children.put(name, child);
        return child;
    }
}
