// This example shows the core data model of SOIL Core in Java:
// values, samples, and the SampleTree. It builds and reads a tree entirely
// in memory, no transport layer required.
//
// Run it after building the project:
//   ./mvnw -q compile
//   java -cp "target/classes:$(find ~/.m2 -name 'annotations-*.jar' | head -1)" \
//        de.dlr.soil.examples.Library

package de.dlr.soil.examples;

import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;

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
            System.out.println(indent + entry.getKey() + " -> " +
                (newest == null ? "(no sample)" : newest.value()));
            printTree(node, indent + "  ");
        }
    }

    public static void main(String[] args) {
        // 1. Build a SampleTree.
        //    Children are addressed by their name, so a tree works like a folder structure.
        SampleTree library = new SampleTree();

        // Add a book under the path "books". The value is a MAP value.
        library.addChild("books", new Book("The Little Prince", "Antoine de Saint-Exupery", 1943).toValue());
        library.addChild("books", new Book("1984", "George Orwell", 1949).toValue());

        // Add a history of visitor numbers under a different path.
        library.addChild("visitors", Value.of(1200L));   // visitor count, day 1
        library.addChild("visitors", Value.of(1350L));   // visitor count, day 2

        System.out.println("=== Stored tree ===");
        printTree(library, "  ");

        // 2. Read the latest sample at a path.
        SampleTree books = library.getChild("books");
        Sample latestBook = books.newestSample();
        System.out.println("\n=== Latest book at path 'books' ===");
        System.out.println("title: " +
            ((Value.MapValue) latestBook.value()).mapValue().get("title").rawValue());

        // 3. Read a whole historical path as a list of samples.
        List<Sample> allVisits = library.getChild("visitors").samples();
        Sample firstVisit = allVisits.getFirst();
        System.out.println("\n=== First visitor count ===");
        System.out.println("count: " + firstVisit.value() + " @ " + firstVisit.timestamp());

        // 4. Round-trip a book through its Value.
        Book parsed = Book.fromValue(latestBook.value());
        System.out.println("\n=== Round-trip a book ===");
        System.out.println(parsed.title() + " by " + parsed.author() + " (" + parsed.year() + ")");
    }
}
