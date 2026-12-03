package de.dlr.soil.data;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;

/**
 * Names of nodes and keys of maps are compared by their meaning, not by their bytes:
 * Strings that are equivalent according to Unicode canonical equivalence are treated as equal
 * (see Model.md, "Strings and names").
 * <br>
 * The equivalent strings are represented by the normalization form C (NFC),
 * which is used for path components, child names and map keys.
 */
public final class Names {

    private Names() { }

    /**
     * Get the normalized representation of a name.
     * @param name The name of a path component, child node, or map key
     * @return The name in the normalization form C. Equivalent names have the same result.
     */
    public static @NotNull String normalize(@NotNull String name) {
        if (isAscii(name) || Normalizer.isNormalized(name, Normalizer.Form.NFC)) {
            return name;
        }
        return Normalizer.normalize(name, Normalizer.Form.NFC);
    }

    /**
     * Normalize a list of names.
     * @param names The names of path components
     * @return The same list if all names are normalized, otherwise a new list with normalized names
     */
    public static @NotNull List<String> normalize(@NotNull List<String> names) {
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (!normalize(name).equals(name)) {
                List<String> result = new ArrayList<>(names.size());
                for (String other : names) {
                    result.add(normalize(other));
                }
                return result;
            }
        }
        return names;
    }

    /**
     * Normalize the keys of a map.
     * <br>
     * If several keys are equivalent, then the last entry in the iteration order of the map is used.
     * @param map The map with keys that may not be normalized
     * @return The same map if all keys are normalized, otherwise a new map with normalized keys
     * @param <V> The type of the values
     */
    public static <V> @NotNull Map<String, V> normalizeKeys(@NotNull Map<String, V> map) {
        for (String key : map.keySet()) {
            if (!normalize(key).equals(key)) {
                Map<String, V> result = new LinkedHashMap<>();
                for (Map.Entry<String, V> entry : map.entrySet()) {
                    result.put(normalize(entry.getKey()), entry.getValue());
                }
                return result;
            }
        }
        return map;
    }

    private static boolean isAscii(@NotNull String name) {
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) >= 0x80) {
                return false;
            }
        }
        return true;
    }
}
