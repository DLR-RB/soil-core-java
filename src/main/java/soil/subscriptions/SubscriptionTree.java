package soil.subscriptions;

import java.util.*;

import soil.primitives.Path;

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

    public SubscriptionTree() {}

    // ------------------- Properties -------------------

    public boolean hasRules() {
        return !inclusions.isEmpty() || !exclusions.isEmpty();
    }

    public int numberOfRules() {
        return inclusions.size() + exclusions.size();
    }

    public int totalNumberOfRules() {
        int total = numberOfRules();
        for (SubscriptionTree child : children.values()) {
            total += child.totalNumberOfRules();
        }
        return total;
    }

    public boolean hasSubscriptionRulesInTree() {
        if (hasRules()) return true;
        for (SubscriptionTree child : children.values()) {
            if (child.hasSubscriptionRulesInTree()) return true;
        }
        return false;
    }

    public boolean isEmpty() {
        return !hasRules() && children.isEmpty();
    }

    public int numberOfNodes() {
        int total = 1; // count self
        for (SubscriptionTree child : children.values()) {
            total += child.numberOfNodes();
        }
        return total;
    }

    // ------------------- Root Interface -------------------

    public void include(Path path, Long depth) {
        findOrCreateNode(path).include(depth);
    }

    public void exclude(Path path, Long depth) {
        findOrCreateNode(path).exclude(depth);
    }

    public void deleteRulesAt(Path path, Long depth) {
        List<SubscriptionTree> nodes = existingNodes(path);
        if (nodes.size() != path.size() + 1) return; // node doesn't exist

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

    // ------------------- Subscription Modifications -------------------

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
        if (depth != null && depth == 0) return;

        Long newDepth = depth != null ? depth - 1 : null;
        children.entrySet().removeIf(entry -> {
            SubscriptionTree child = entry.getValue();
            child.deleteRules(newDepth);
            return child.isEmpty();
        });
    }

    // ------------------- Subscription Queries -------------------

    public boolean isSubscribed(Path path) {
        List<SubscriptionTree> nodes = existingNodes(path);
        for (int level = nodes.size() - 1; level >= 0; level--) {
            SubscriptionTree node = nodes.get(level);
            int relativeDepth = path.size() - level;
            Boolean included = node.isIncluded(relativeDepth);
            if (included != null) return included;
        }
        return false;
    }

    private Boolean isIncluded(int depth) {
        Long inclusion = inclusions.stream().filter(d -> d >= depth).findFirst().orElse(null);
        if (inclusion == null) {
            if (exclusions.stream().anyMatch(d -> d >= depth)) return false;
            return null;
        }
        Long exclusion = exclusions.stream().filter(d -> d >= depth).findFirst().orElse(null);
        if (exclusion == null) return true;
        return inclusion < exclusion;
    }

    // ------------------- Tree Helpers -------------------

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
            if (node == null) break;
            nodes.add(node);
        }
        return nodes;
    }

    // ------------------- Utilities -------------------

    private void insertIntoSorted(List<Long> list, Long value) {
        if (value == null) {
            list.add(0, null); // treat null as smallest
            return;
        }
        int index = 0;
        while (index < list.size()) {
            Long current = list.get(index);
            if (current == null || current > value) break;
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
            for (Long depth : inclusions) lines.add("- include(" + (depth == null ? "null" : depth) + ")");
            for (Long depth : exclusions) lines.add("- exclude(" + (depth == null ? "null" : depth) + ")");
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
}
