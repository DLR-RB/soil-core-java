package soil.debug;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import soil.components.Receiver;
import soil.primitives.Path;
import soil.primitives.Sample;
import soil.primitives.SampleTree;

/**
 * A simple receiver that prints all received data to system out.
 */
public class PrintReceiver implements Receiver {

    private final DateTimeFormatter formatter;

    public PrintReceiver() {
        formatter = DateTimeFormatter.ofPattern("HH:mm:ss dd.MM.yyyy");
    }

    @Override
    public @NotNull CompletableFuture<Void> receive(@NotNull SampleTree tree, @NotNull Path path) {
        print(tree, path);
        return CompletableFuture.completedFuture(null);
    }

    private String convertPath(@NotNull Path path) {
        return String.join(">", path.getComponents());
    }

    private String convertTime(@Nullable Instant time) {
        if (time == null) {
            return "Now";
        }
        // convert to a timezone (required for date/time formatting)
        ZonedDateTime zdt = time.atZone(ZoneId.systemDefault());

        // format it
        return zdt.format(formatter);
    }

    private void print(@NotNull SampleTree tree, @NotNull Path path) {
        String pathString = convertPath(path);
        for (Sample sample: tree.samples()) {
            String timeString = convertTime(sample.timestamp());
            System.out.println(pathString + ": " + sample.value() + " (" + timeString + ")");
        }
        for (Map.Entry<String, SampleTree> child : tree.children().entrySet()) {
            print(child.getValue(), path.appending(child.getKey()));
        }
    }
}
