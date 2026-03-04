package soil.nodes;

import soil.components.ObservableStorage;
import soil.components.Receiver;
import soil.components.Subscription;
import soil.primitives.Path;

public interface ObservableNode {

    ObservableStorage observableStorage();

    Path path();

    // MARK: Subscriptions

    /** Register an observer for changes to this node (without children) */
    default Subscription observe(Receiver receiver) {
        Subscription sub = observableStorage().subscribe(receiver);
        sub.include(path(), 0L); // 0 = only this node
        return sub;
    }

    /** Register an observer for changes to this node, including the sub-tree */
    default Subscription observeSubtree(Receiver receiver, long depth) {
        Subscription sub = observableStorage().subscribe(receiver);
        sub.include(path(), depth);
        return sub;
    }
}
