package de.dlr.soil.debug;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import de.dlr.soil.components.Receiver;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;

/**
 * A simple receiver that prints all received data to system out.
 */
public class PrintReceiver implements Receiver {

    private final DateTimeFormatter formatter;

    /**
     * Create a receiver that prints to stdout using a European date format
     */
    public PrintReceiver() {
        this("HH:mm:ss dd.MM.yyyy");
    }

    /**
     * Create a print receiver with a custom date format
     * @param formatter The formatter to use for timestamps
     */
    public PrintReceiver(DateTimeFormatter formatter) {
        this.formatter = formatter;
    }

    /**
     * Create a print receiver with a custom date format
     * @param dateFormat The string format to provide to the DateTimeFormatter
     */
    public PrintReceiver(String dateFormat) {
        this(DateTimeFormatter.ofPattern(dateFormat));
    }

    @Override
    public @NotNull CompletableFuture<Void> accept(@NotNull SampleTree tree, @NotNull Path path) {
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
        for (Map.Entry<String, SampleTree> child : tree.children.entrySet()) {
            print(child.getValue(), path.appending(child.getKey()));
        }
    }
}
