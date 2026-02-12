package soil.primitives;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

/**
 * Represents a SOIL path: an ordered list of path components identifying a state, input, or output.
 * <p>
 * Each component is a string, analogous to Swift's PathComponent.
 * </p>
 */
public final class Path implements Comparable<Path> {

    /** The list of path components (immutable copy). */
    private final List<String> components;

    // -------------------------------------------------------------------------
    // Constructors
    // -------------------------------------------------------------------------

    /**
     * Creates a Path from a list of strings.
     * Makes an immutable copy of the provided list.
     *
     * @param components the path components
     * @throws NullPointerException if components or any element is null
     */
    public Path(@NotNull List<String> components) {
        // We fail for null, because we assume that providing null to a path is likely a bug,
        // which is better caught than automatically converted to an empty path.
        Objects.requireNonNull(components, "path cannot be null");

        // Check that no component is null
        // We also assume that this would be a bug
        for (String s: components) {
            Objects.requireNonNull(s, "path component cannot be null");
        }
        this.components = List.copyOf(components);
    }

    /**
     * Creates a Path from varargs.
     *
     * @param components path components
     */
    public Path(String... components) {
        for (String s: components) {
            Objects.requireNonNull(s, "path component cannot be null");
        }
        this.components = List.of(components);
    }

    /**
     * Create a path from an exising path and a new component
     * @param original The existing path
     * @param component The component to append
     */
    private Path(List<String> original, String component) {
        components = new ArrayList<>(original.size() + 1);
        components.addAll(original);
        components.add(component);
    }

    /**
     * Creates a Path from varargs.
     *
     * @param components path components
     * @return The path from the provided components
     */
    public static Path of(String... components) {
        return new Path(components);
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    /** Returns the list of components. Immutable. */
    public List<String> getComponents() {
        return components;
    }

    /** Returns the number of components in the path. */
    public int size() {
        return components.size();
    }

    /** Returns the component at the given index. */
    public String get(int index) {
        return components.get(index);
    }

    public Path copy() {
        return new Path(components);
    }

    /** Indicate if the path does not contain any components */
    public boolean isEmpty() {
        return components.isEmpty();
    }

    /**
     * Create a new path with the additional component appended.
     * @param component The component to append
     * @return The new path with the appended component.
     */
    public Path appending(String component) {
        return new Path(components, component);
    }

    // -------------------------------------------------------------------------
    // Path operations
    // -------------------------------------------------------------------------

    /**
     * Checks if this path starts with the given prefix path.
     *
     * @param prefix the path to check as prefix
     * @return true if this path starts with the prefix
     */
    public boolean hasPrefix(Path prefix) {
        if (this.size() < prefix.size()) {
            return false;
        }
        for (int i = 0; i < prefix.size(); i++) {
            if (!this.get(i).equals(prefix.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns a new path with the given prefix removed.
     * <p>
     * If the path does not start with the prefix, the original path is returned.
     * </p>
     *
     * @param prefix the prefix to remove
     * @return a new Path without the prefix
     */
    public Path removingPrefix(Path prefix) {
        if (!hasPrefix(prefix)) {
            return this;
        }
        return new Path(components.subList(prefix.size(), components.size()));
    }

    // -------------------------------------------------------------------------
    // Comparable
    // -------------------------------------------------------------------------

    /**
     * Compares paths lexicographically by their components.
     * Shorter paths come before longer paths if the prefix matches.
     *
     * Examples:
     * <pre>
     * ["a","b"] < ["b"] // true
     * ["a","b"] < ["a","c"] // true
     * ["a","b"] < ["a","b","c"] // true
     * </pre>
     *
     * @param other the path to compare to
     * @return negative if this < other, 0 if equal, positive if this > other
     */
    @Override
    public int compareTo(Path other) {
        int minCount = Math.min(this.size(), other.size());
        for (int i = 0; i < minCount; i++) {
            int cmp = this.get(i).compareTo(other.get(i));
            if (cmp != 0) {
                return cmp;
            }
        }
        return this.size() - other.size();
    }

    // -------------------------------------------------------------------------
    // Equality / Hash
    // -------------------------------------------------------------------------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Path other)) return false;
        return this.components.equals(other.components);
    }

    @Override
    public int hashCode() {
        return components.hashCode();
    }

    @Override
    public String toString() {
        return components.toString();
    }
}
