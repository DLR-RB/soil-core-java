package de.dlr.soil.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

/**
 * Represents a SOIL path: an ordered list of path components identifying a state, input, or output.
 * <p>
 * Each component is a string.
 * </p>
 */
public final class Path implements Comparable<Path> {

    /** The list of path components */
    private final @NotNull List<String> components;

    // MARK: Constructors

    /**
     * Creates a Path from a list of strings.
     * The provided list is stored internally.
     * Be careful if the list may be mutated after the path object is created.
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
        this.components = Names.normalize(components);
    }

    /**
     * Creates a Path from varargs.
     *
     * @param components path components
     */
    public Path(@NotNull String... components) {
        for (String s: components) {
            Objects.requireNonNull(s, "path component cannot be null");
        }
        this.components = Names.normalize(List.of(components));
    }

    /**
     * Create a path from an exising path and a new component
     * @param original The existing path
     * @param component The component to append
     */
    private Path(List<String> original, String component) {
        components = new ArrayList<>(original.size() + 1);
        components.addAll(original);
        components.add(Names.normalize(component));
    }

    /**
     * Create a path from an exising path and an added suffix
     * @param original The existing path
     * @param suffix The suffix to append
     */
    private Path(List<String> original, List<String> suffix) {
        components = new ArrayList<>(original.size() + suffix.size());
        components.addAll(original);
        components.addAll(Names.normalize(suffix));
    }

    /**
     * Create a path from an exising path and an added suffix
     * @param original The existing path
     * @param suffix The suffix to append
     */
    private Path(List<String> original, String[] suffix) {
        components = new ArrayList<>(original.size() + suffix.length);
        components.addAll(original);
        Collections.addAll(components, Names.normalize(Arrays.asList(suffix)).toArray(String[]::new));
    }

    /**
     * Creates a Path from varargs.
     *
     * @param components path components
     * @return The path from the provided components
     */
    public static @NotNull Path of(String... components) {
        return new Path(components);
    }

    /**
     * Create a path with no components
     * @return The empty path
     */
    public static @NotNull Path empty() {
        return new Path();
    }

    // MARK: Accessors

    /**
     * Returns the list of components.
     * @return The components of the path
     */
    public @NotNull List<String> getComponents() {
        return components;
    }

    /**
     * Returns the number of components in the path.
     * @return The number of components
     */
    public int size() {
        return components.size();
    }

    /**
     * Returns the component at the given index.
     * @param index The index of the component in the path
     * @return The component at the index
     * @throws IndexOutOfBoundsException if the index is invalid
     */
    public @NotNull String get(int index) throws IndexOutOfBoundsException {
        return components.get(index);
    }

    /**
     * Create a copy of the path with an immutable copy of the components.
     * @return a copy of the path
     */
    public @NotNull Path copy() {
        return new Path(List.copyOf(components));
    }

    /**
     * Indicate if the path does not contain any components
     * @return true, if the path has no components
     */
    public boolean isEmpty() {
        return components.isEmpty();
    }

    /**
     * Create a new path with the additional component appended.
     * @param component The component to append
     * @return The new path with the appended component.
     */
    public @NotNull Path appending(String component) {
        return new Path(components, component);
    }

    /**
     * Create a new path with the additional suffix appended.
     * @param suffix The suffix to append
     * @return The new path with the appended suffix.
     */
    public @NotNull Path appending(String... suffix) {
        return new Path(components, suffix);
    }

    /**
     * Create a new path with the additional suffix appended.
     * @param suffix The suffix to append
     * @return The new path with the appended suffix.
     */
    public @NotNull Path appending(List<String> suffix) {
        return new Path(components, suffix);
    }

    /**
     * Create a new path from this path with a suffix appended.
     * @param suffix The path to append
     * @return A new path consisting of the joined paths
     */
    public @NotNull Path appending(Path suffix) {
        if (suffix.isEmpty()) {
            return this;
        }
        return new Path(components, suffix.components);
    }

    /**
     * Return the first component of the path.
     * @return The first component of the path.
     * @throws NoSuchElementException - if the path is empty
     */
    public @NotNull String getFirst() throws NoSuchElementException {
        return components.getFirst();
    }

    /**
     * Return the path with the first component removed
     * @return The path without the first component
     */
    public @NotNull Path dropFirst() {
        return new Path(components.subList(1, components.size()));
    }

    /**
     * Remove a number of components from the front of the path, and return the result as a new path.
     * @param count The number of components to remove from the front
     * @return The path without the given number of leading components removed
     */
    public @NotNull Path dropFirst(int count) {
        if (count <= 0) {
            return this;
        }
        if (count >= components.size()) {
            return Path.empty();
        }
        return new Path(components.subList(count, components.size()));
    }

    /**
     * Remove the last component of the path, and return the result as a new path.
     * @return The remaining path after dropping the trailing component
     */
    public @NotNull Path dropLast() {
        return dropLast(1);
    }

    /**
     * Remove a number of components from the end of the path, and return the result as a new path.
     * @param count The number of components to drop.
     * @return The remaining path after dropping the trailing components
     */
    public @NotNull Path dropLast(int count) {
        if (count <= 0) {
            return this;
        }
        if (count >= components.size()) {
            return Path.empty();
        }
        return new Path(components.subList(0, components.size() - count));
    }

    /**
     * Gets the last element of this path.
     * @return the retrieved element
     * @throws NoSuchElementException - if the path is empty
     */
    public @NotNull String getLast() throws NoSuchElementException {
        return components.getLast();
    }

    // MARK: Path operations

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
    public @NotNull Path removingPrefix(Path prefix) {
        if (!hasPrefix(prefix)) {
            return this;
        }
        return new Path(components.subList(prefix.size(), components.size()));
    }

    // MARK: Comparable

    /**
     * Compares paths lexicographically by their components.
     * Shorter paths come before longer paths if the prefix matches.
     * <br>
     * Examples:
     * <pre>
     * ["a","b"] is smaller than ["b"]
     * ["a","b"] is smaller than ["a","c"]
     * ["a","b"] is smaller than ["a","b","c"]
     * </pre>
     *
     * @param other the path to compare to
     * @return negative if this is smaller than other, 0 if equal, positive if this is larger than other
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

    // MARK: Equality / Hash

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
