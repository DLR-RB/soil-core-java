package de.dlr.soil.connection;

import java.util.concurrent.CopyOnWriteArrayList;
import org.jetbrains.annotations.NotNull;
import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.SampleTree;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A component that can act as a receiver and forward data to multiple other receivers
 */
public class MultiDistributor implements Receiver {

    private final CopyOnWriteArrayList<Receiver> receivers;

    /**
     * Create an empty distributor
     */
    public MultiDistributor() {
        this(List.of());
    }

    /**
     * Create a distributor with receivers
     * @param receivers The receivers of all data. The list is copied
     */
    public MultiDistributor(List<Receiver> receivers) {
        this.receivers = new CopyOnWriteArrayList<>(receivers);
    }

    /**
     * Create a distributor with receivers
     * @param receivers The receivers of all data
     */
    public MultiDistributor(Receiver... receivers) {
        this(Arrays.asList(receivers));
    }

    /**
     * Add a receiver to the list of receivers
     * @param receiver The receiver to add
     */
    public void addReceiver(Receiver receiver) {
        receivers.addIfAbsent(receiver);
    }

    /**
     * Remove a receiver from the list of receivers
     * @param receiver The receiver to remove
     */
    public void removeReceiver(Receiver receiver) {
        receivers.remove(receiver);
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
        return CompletableFuture.allOf(
                receivers.stream().map(receiver -> receiver.accept(tree, path)).toArray(CompletableFuture[]::new)
        );
    }
}
