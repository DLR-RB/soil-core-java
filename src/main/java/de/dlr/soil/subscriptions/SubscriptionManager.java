package de.dlr.soil.subscriptions;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.dlr.soil.components.Observable;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Tree;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Internal class that implements the main subscription proxy logic.
 * It mainly exists to act as a receiver for the data from the observable,
 * without exposing the receiver interface publicly.
 */
class SubscriptionManager implements Receiver {

    private final Observable observed;

    private final Map<Integer, Subscription> subscriptions;

    private final Map<Integer, SubscriptionTree> rules;

    private final Tree<Optional<Long>> outgoingRules;

    /**
     * Create a subscription manager
     * The manager should not be created directly.
     * Use SubscriptionProxy instead.
     * @param observed The observed observable
     */
    SubscriptionManager(Observable observed) {
        this.observed = observed;
        subscriptions = new ConcurrentHashMap<>();
        rules = new ConcurrentHashMap<>();
        outgoingRules = new Tree<>();
        observed.setReceiver(this);
    }

    /**
     * Create a new subscription with a receiver
     * @param receiver The receiver of the subscription data
     * @return The subscription to manage the rules
     */
    public synchronized Subscription createSubscription(@Nullable Receiver receiver) {
        Subscription subscription = new Subscription(this, receiver);
        subscriptions.put(subscription.getId(), subscription);
        rules.put(subscription.getId(), new SubscriptionTree());
        return subscription;
    }

    /**
     * Remove a subscription from the manager
     * @param subscription The subscription to remove
     * @return A future to wait for completion of the updated rules
     */
    public synchronized @NotNull CompletableFuture<Void> removeSubscription(@NotNull Subscription subscription) {
        subscriptions.remove(subscription.getId());
        rules.remove(subscription.getId());

        // Once we delete a rule, we need to compute the new outgoing tree,
        // and update the remote subscription rules
        return updateRemoteRules();
    }

    // MARK: Receiver

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        // Forward data to all subscriptions
        return CompletableFuture.allOf(
                subscriptions
                        .values()
                        .stream()
                        .map(s -> s.distribute(tree, path))
                        .toArray(CompletableFuture[]::new)
        );
    }

    // MARK: Subscription management

    /**
     * Include a path in the subscription.
     *
     * @param subscription The subscription that is being updated
     * @param path the path to include
     * @param depth the depth of the inclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until inclusion is complete
     */
    public synchronized @NotNull CompletableFuture<Void> subscribe(int subscription, @NotNull Path path, Long depth) {
        // Add the rule to the subscription rules
        SubscriptionTree subscriptionTree = rules.get(subscription);
        if (subscriptionTree == null) {
            // Subscription not found
            return CompletableFuture.completedFuture(null);
        }
        subscriptionTree.include(path, depth);

        // Update the combined subscription tree
        if (include(path, depth)) {
            return observed.subscribe(path, depth);
        }
        // Included parts already covered by other subscription
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Insert the include rule into the output rules,
     * if not covered by another rule
     * @param path The path of the rule
     * @param depth The depth of the rule
     * @return true, if the rule was added
     */
    private boolean include(@NotNull Path path, @Nullable Long depth) {
        // We update the value if none is set for the path,
        // or if the new value is larger than the current
        List<Tree<Optional<Long>>> nodes = outgoingRules.nodesAlongPath(path);
        // There are three states:
        //     value == null -> Nothing set for the node
        //     value.isEmpty() -> Null is set
        //     value.isPresent() -> Some finite depth is set
        int levelsAboveRule = path.size() + 1;
        for (Tree<Optional<Long>> node: nodes) {
            levelsAboveRule -= 1;
            if (node.value == null) {
                // Node contains no depth, so it doesn't cover the new rule
                continue;
            }
            if (node.value.isEmpty()) {
                // Node contains depth 'null', which covers everything
                // so we don't need the new rule
                return false;
            }
            // Node contains a finite depth
            if (depth == null) {
                // New rule has depth null, which can't be covered by a finite depth above
                continue;
            }
            long existing = node.value.get();
            if (existing - levelsAboveRule >= depth) {
                // The rule at the current node completely covers the new rule
                return false;
            }
        }

        // After checking all nodes, and not being covered,
        // we add the rule to the last node
        nodes.getLast().value = Optional.ofNullable(depth);
        return true;
    }

    /**
     * Exclude a path from the subscription.
     *
     * @param subscription The subscription that is being updated
     * @param path the path to exclude
     * @param depth the depth of the exclusion; null indicates the full subtree
     * @return a request handle that can be used to wait until exclusion is complete
     */
    public synchronized @NotNull CompletableFuture<Void> unsubscribe(int subscription, @NotNull Path path, Long depth) {
        // Add the rule to the subscription rules
        SubscriptionTree subscriptionTree = rules.get(subscription);
        if (subscriptionTree == null) {
            // Subscription not found
            return CompletableFuture.completedFuture(null);
        }
        subscriptionTree.exclude(path, depth);

        // We currently don't forward exclusion rules,
        // because it would require some quite advanced logic
        // to determine which exclude rules can actually be used.
        // Inclusions from other subscriptions may require some of the data being excluded by a rule.
        // We would also need to check if an exclusion would need to be removed
        // for every new inclusion rule that overlaps.
        // The current approach will result in some unused data being observed.
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Delete subscription rules at a path with a given depth.
     *
     * @param subscription The subscription that is being updated
     * @param path the path for which to delete rules
     * @param depth the depth of the deletion
     * @return a request handle that can be used to wait until the deletion is complete
     */
    public synchronized @NotNull CompletableFuture<Void> deleteRules(int subscription, @NotNull Path path, Long depth) {
        // Add the rule to the subscription rules
        SubscriptionTree subscriptionTree = rules.get(subscription);
        if (subscriptionTree == null) {
            // Subscription not found
            return CompletableFuture.completedFuture(null);
        }
        subscriptionTree.deleteRulesAt(path, depth);

        // Once we delete a rule, we need to compute the new outgoing tree,
        // and update the remote subscription rules
        return updateRemoteRules();
    }

    /**
     * Check if a particular path is covered by the current subscription rules.
     * @param subscription The id of the subscription to check
     * @param path The path to check against the subscription rules
     * @return `true`, if the path matches
     */
    public synchronized boolean isSubscribed(int subscription, Path path) {
        SubscriptionTree tree = rules.get(subscription);
        if (tree == null) {
            return false;
        }
        return tree.isSubscribed(path);
    }

    /**
     * Use the subscription rules to remove all excluded parts of a tree.
     * @param subscription The id of the subscription for which to reduce the tree
     * @param tree The original tree to strip
     * @param path The path of the tree in relation to the subscription tree
     * @return The reduced tree, if any inclusion rules match, otherwise `null`
     */
    public synchronized @Nullable SampleTree reduce(int subscription, @NotNull SampleTree tree, @NotNull Path path) {
        SubscriptionTree node = rules.get(subscription);
        if (node == null) {
            return null;
        }
        return node.reduce(tree, path);
    }

    // MARK: Rule updates

    private @NotNull CompletableFuture<Void> updateRemoteRules() {
        // Go through the full tree, and collect all inclusion rules in a single tree
        // We only need to collect the ones with the highest depth
        return updateRemoteRules(outgoingRules, rules.values().stream().toList(), Path.of());
    }

    private @NotNull CompletableFuture<Void> updateRemoteRules(Tree<Optional<Long>> out, @NotNull List<SubscriptionTree> subscriptions, Path path) {
        // Update the current node
        CompletableFuture<Void> future = updateRule(out, subscriptions, path);

        // Find all children, of both the outgoing rules and the subscriptions
        Set<String> names = new HashSet<>(out.children.keySet());
        for (SubscriptionTree tree: subscriptions) {
            names.addAll(tree.children.keySet());
        }
        // For all children, update the rules recursively
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        futures.add(future);
        for (String name: names) {
            Tree<Optional<Long>> outChild = out.getOrCreateChild(name);
            // Select only subscriptions that have a child node for the name
            List<SubscriptionTree> subscriptionChildren = subscriptions
                    .stream()
                    .flatMap(subscription ->
                        Optional.ofNullable(subscription.getChild(name)).stream()
                    )
                    .toList();
            futures.add(updateRemoteRules(outChild, subscriptionChildren, path.appending(name)));
        }
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private @NotNull CompletableFuture<Void> updateRule(Tree<Optional<Long>> out, @NotNull List<SubscriptionTree> subscriptions, Path path) {
        // Determine the largest subscription for this node
        Optional<Optional<Long>> largest = largestDepthInList(subscriptions);

        if (largest.isEmpty()) {
            if (out.value == null) {
                // No future depth, and no current depth, so nothing to do
                return CompletableFuture.completedFuture(null);
            }
            // Remove the existing rule and don't add a new one
            out.value = null;
            return observed.deleteRules(path, 0L);
        }

        Optional<Long> newDepth = largest.get();
        Long depth = newDepth.orElse(null);
        if (out.value == null) {
            // No previous rule, so just add the new rule
            out.value = newDepth;
            return observed.subscribe(path, depth);
        }
        Long previous = out.value.orElse(null);
        // Check if the depths are different
        if (Objects.equals(previous, depth)) {
            // No change
            return CompletableFuture.completedFuture(null);
        }
        // Remove the previous depth, and add the new one
        out.value = newDepth;
        return observed.deleteRules(path, 0L).thenCompose(r -> observed.subscribe(path, depth));
    }

    private Optional<Optional<Long>> largestDepthInList(List<SubscriptionTree> subscriptions) {
        // Largest is null, if no depth has been found yet
        // For any depth that is null, we return immediately without storing it
        Long largest = null;
        for (SubscriptionTree subscriptionTree : subscriptions) {
            if (subscriptionTree.value == null) {
                continue;
            }
            if (!subscriptionTree.value.hasInclusions()) {
                continue;
            }
            Long depth = subscriptionTree.value.largestInclusion();
            if (depth == null) {
                return Optional.of(Optional.empty());
            }
            // Here depth is non-null
            if (largest == null || depth > largest) {
                largest = depth;
            }
        }
        if (largest == null) {
            // No subscription with any depth found
            return Optional.empty();
        }
        return Optional.of(Optional.of(largest));
    }
}
