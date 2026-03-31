package soil.primitives;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record MessageTree(
    @Nullable Value value,
    @Nullable Instant time,
    @NotNull List<Sample> samples,
    @NotNull Map<String, MessageTree> children
) {

    public MessageTree(@Nullable Value value, @Nullable Instant time, @NotNull List<Sample> samples, @NotNull Map<String, MessageTree> children) {
        if (value == null && time == null && samples.size() == 1) {
            Sample sample = samples().getFirst();
            this.value = sample.value();
            this.time = sample.timestamp();
            this.samples = List.of();
        } else {
            this.value = value;
            this.time = time;
            this.samples = samples;
        }
        this.children = children;
    }

    public MessageTree() {
        this(null, null, List.of(), Map.of());
    }

    public MessageTree(@Nullable Value value, @Nullable Instant time) {
        this(value, time, List.of(), Map.of());
    }

    public MessageTree(@NotNull List<Sample> samples, @NotNull Map<String, MessageTree> children) {
        this(null, null, samples, children);
    }

    public MessageTree(@NotNull List<Sample> samples) {
        this(samples, Map.of());
    }

    public MessageTree(@NotNull Map<String, MessageTree> children) {
        this(List.of(), children);
    }

    public static MessageTree from(SampleTree tree) {
        Map<String, MessageTree> children = MessageTree.children(tree.children());
        List<Sample> samples = tree.samples();
        if (samples == null) {
            return new MessageTree(null, null, List.of(), children);
        } else if (samples.size() == 1) {
            Sample sample = samples.getFirst();
            return new MessageTree(sample.value(), sample.timestamp(), List.of(), children);
        } else {
            return new MessageTree(null, null, samples, children);
        }
    }

    static @Nullable Map<String, MessageTree> children(@Nullable Map<String, SampleTree> children) {
        if (children == null || children.isEmpty()) {
            return Map.of();
        }
        return children.entrySet()
            .stream()
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                e -> MessageTree.from(e.getValue())
            ));
    }

    public static MessageTree empty() {
        return new MessageTree();
    }

    public boolean isEmpty() {
        if (value != null) {
            return false;
        }
        if (!samples.isEmpty()) {
            return false;
        }
        for (MessageTree child : children.values()) {
            if (!child.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Returns all samples in the message (not necessarily sorted) */
    public List<Sample> allSamples() {
        if (value == null) {
            return samples;
        }
        var all = new java.util.ArrayList<Sample>();
        all.add(new Sample(value, time != null ? time : Instant.now()));
        all.addAll(samples);
        return all;
    }

    String contentDescription() {
        String result = "";
        if (value != null) {
            result += value.toString();
        } else {
            result += "null";
        }
        if (!samples.isEmpty()) {
            result += samples.size() + " samples";
        }
        if (!children.isEmpty()) {
            result += children.size() + " children";
        }
        return result;
    }
}
