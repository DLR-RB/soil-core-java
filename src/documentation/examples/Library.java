// This example shows the core data model of SOIL Core in Java:
// values, samples, and the SampleTree. It builds and reads a tree entirely
// in memory, no transport layer required.
//
// Run it from the repository root:
//   mvn -q test-compile exec:java -Dexec.mainClass=de.dlr.soil.examples.Library

package de.dlr.soil.examples;

import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class Library {

    // A book serialized as a SOIL MAP value: {title, author, year}.
    // SOIL has no "objects" - everything is a Value tree, like JSON.
    record Book(String title, String author, int year) {
        Value toValue() {
            return new Value.MapValue(Map.of(
                "title", new Value.StringValue(title),
                "author", new Value.StringValue(author),
                "year", new Value.IntegerValue(year)
            ));
        }

        static Book fromValue(Value value) {
            Map<String, Value> m = value.mapValue();
            Value title = m.get("title");
            Value author = m.get("author");
            Value year = m.get("year");
            return new Book(
                (String) title.rawValue(),
                (String) author.rawValue(),
                ((Number) year.rawValue()).intValue()
            );
        }
    }

    // Print a tree in an indented, human-readable form.
    static void printTree(SampleTree tree, String indent) {
        for (var entry : tree.children.entrySet()) {
            var node = entry.getValue();
            Sample newest = node.newestSample();
            System.out.println(indent + entry.getKey() +
                (newest == null ? "" : " -> " + newest.value()));
            printTree(node, indent + "  ");
        }
    }

    public static void main(String[] args) {
        // 1. Build a SampleTree.
        //    Children are addressed by their name, so a tree works like a folder structure.
        SampleTree library = new SampleTree();

        // Each book is its own node below "books", with a MAP value.
        SampleTree books = new SampleTree();
        books.addChild("little-prince", new Book("The Little Prince", "Antoine de Saint-Exupery", 1943).toValue());
        books.addChild("1984", new Book("1984", "George Orwell", 1949).toValue());
        library.merge(books, Path.of("books"));

        // A node can hold a history: several samples, each with its own timestamp.
        // A SampleTree is a plain container, so make sure that the timestamps differ.
        // Components like storages keep only one sample per timestamp.
        Instant day1 = Instant.parse("2020-01-01T00:00:00Z");
        library.addChild("visitors", Value.of(1200L), day1);
        library.addChild("visitors", Value.of(1350L), day1.plus(Duration.ofDays(1)));

        System.out.println("=== Stored tree ===");
        printTree(library, "  ");

        // 2. Read the newest sample of a node.
        Sample visitorsNow = library.getChild("visitors").newestSample();
        System.out.println("\n=== Latest visitor count ===");
        System.out.println(visitorsNow.value() + " @ " + visitorsNow.timestamp());

        // 3. Read the history of a node as a list of samples.
        List<Sample> allVisits = library.getChild("visitors").samples();
        System.out.println("\n=== All visitor counts ===");
        for (Sample sample : allVisits) {
            System.out.println(sample.value() + " @ " + sample.timestamp());
        }

        // 4. Round-trip a book through its Value.
        Sample stored = library.getChild("books").getChild("1984").newestSample();
        Book parsed = Book.fromValue(stored.value());
        System.out.println("\n=== Round-trip a book ===");
        System.out.println(parsed.title() + " by " + parsed.author() + " (" + parsed.year() + ")");
    }
}
