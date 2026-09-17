package soil.subscriptions;

import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.data.BaseTree;
import soil.data.Path;
import soil.data.Sample;
import soil.data.SampleTree;

/**
 * A class to manage a single subscription.
 * <br>
 * Data is organized in a tree of nodes, each storing inclusions and exclusions.
 */
public final class SubscriptionTree extends BaseTree<SubscriptionRules, SubscriptionTree> {


    /**
     Create a new subscription tree
     */
    public SubscriptionTree() {
        this(null, new HashMap<>());
    }

    /**
     * Create a subscription tree
     * @param value The value at the root
     * @param children The children of the root
     */
    public SubscriptionTree(@Nullable SubscriptionRules value, @NotNull Map<String, SubscriptionTree> children) {
        super(value, children);
    }

    // MARK: Properties

    /**
     * Indicate if any rules are present
     * @return true, if at least one rule is stored at the root of this tree
     */
    public boolean hasRules() {
        if (value == null) {
            return false;
        }
        return value.hasRules();
    }

    /**
     * The number of rules at this node
     * @return The sum of inclusions and exclusions at the root
     */
    public int numberOfRules() {
        if (value == null) {
            return 0;
        }
        return value.numberOfRules();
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
        getOrCreateTree(path).include(depth);
    }

    /**
     * Add an include rule at this node
     * @param depth The number of levels below this node to include
     */
    public void include(Long depth) {
        if (value == null) {
            value = new SubscriptionRules();
        }
        value.include(depth);
    }

    /**
     * Add an exclusion rule for a path
     * @param path The path of the node
     * @param depth The number of levels to exclude
     */
    public void exclude(Path path, Long depth) {
        getOrCreateTree(path).exclude(depth);
    }

    /**
     * Add an exclude rule for this node
     * @param depth The number of levels below this node to exclude
     */
    public void exclude(Long depth) {
        if (value == null) {
            value = new SubscriptionRules();
        }
        value.exclude(depth);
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

    /**
     * Delete all rules at this node
     * @param depth The number of levels below this node to delete as well
     */
    public void deleteRules(Long depth) {
        if (value != null) {
            value.deleteAllRules();
        }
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
        return nodes.getLast().reduce(tree, nodes.subList(0, nodes.size() - 1));
    }

    /**
     * Get all nodes along a path, including dummy nodes if needed
     * <br>
     * A single dummy node is added multiple times if needed,
     * so the nodes must not be modified while used.
     * @param path The path for which to collect the nodes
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
    public @Nullable SampleTree reduce(
            @NotNull SampleTree tree,
            List<SubscriptionTree> parents) {
        // Note: We always need to check the parents if the node is included,
        // because exclusion and inclusion rules can be applicable only up to a given depth
        boolean nodeIsIncluded = isSubscribed(parents, 0);

        if (!tree.hasChildren()) {
            // Keep the samples, if the node is included
            if (!nodeIsIncluded) {
                return null;
            }
            List<Sample> samples = tree.samples();
            if (samples.isEmpty()) {
                return null;
            }
            return new SampleTree(samples);
        }

        // Precompute the list of parents for each child
        List<SubscriptionTree> childParents = new ArrayList<>(parents);
        childParents.add(this);

        // Compute the reduced children
        Map<String, SampleTree> reduced = new HashMap<>();
        tree.children.forEach((name, child) -> {
            SubscriptionTree childSubscriptions = children.get(name);
            if (childSubscriptions == null) {
                childSubscriptions = new SubscriptionTree();
            }
            SampleTree reducedChild = childSubscriptions.reduce(child, childParents);
            if (reducedChild != null) {
                reduced.put(name, reducedChild);
            }
        });

        List<Sample> samples = nodeIsIncluded ? tree.samples() : Collections.emptyList();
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
        // Check if the node itself defines its subscription status
        Boolean isIncl = isIncluded(depth);
        if (isIncl != null) {
            return isIncl;
        }
        // Check the parent nodes for the subscription
        // Start from the immediate parent, and work to the tree root
        // The first node that defines a rule wins
        int depthBelowNode = depth + 1;
        int indexIntoParents = parentNodes.size() - 1;
        while (indexIntoParents >= 0) {
            SubscriptionTree node = parentNodes.get(indexIntoParents);
            Boolean included = node.isIncluded(depthBelowNode);
            if (included != null) {
                return included;
            }

            depthBelowNode += 1;
            indexIntoParents -= 1;
        }
        // If none of the parents defines a rule, then the node is not included
        return false;
    }

    /**
     * Check if a given depth is included based on the rules stored at this node
     * @param depth The depth to check
     * @return true, if the given depth is included
     */
    private Boolean isIncluded(int depth) {
        if (value == null) {
            return null;
        }
        return value.isIncluded(depth);
    }

    /**
     * Check if this node is included according to its own rule set
     * @return true, if it is explicitly included, null, if no rules are present
     */
    private Boolean isIncluded() {
        if (value == null) {
            return null;
        }
        return value.isIncluded();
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

    /**
     * Return all nodes along a path, while they exist.
     * Includes the root node as the first element
     * @param path The path of the nodes
     * @return A list of nodes along the path
     */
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

    @Override
    protected @NotNull SubscriptionTree self() {
        return this;
    }

    @Override
    protected @NotNull SubscriptionTree create(@Nullable SubscriptionRules value, @NotNull Map<String, SubscriptionTree> children) {
        return new SubscriptionTree(value, children);
    }

    @Override
    protected boolean valueIsEmpty(@NotNull SubscriptionRules value) {
        return value.isEmpty();
    }

    @Override
    protected @NotNull SubscriptionRules mergeValue(@NotNull SubscriptionRules value) {
        if (this.value == null) {
            return value;
        }
        this.value.merge(value);
        return this.value;
    }

    @Override
    protected @NotNull String describeValue(@NotNull SubscriptionRules value) {
        return value.toString();
    }

    @Override
    protected void addDescription(@NotNull SubscriptionRules value, @NotNull StringBuilder builder, @NotNull String indent) {
        builder.append(value);
    }
}
