package org.tenonframework.data.page;

import java.util.Locale;

/**
 * Sort direction used by {@link Order} and {@link Sort}.
 *
 * @author Tang
 */
public enum Direction {

    /** Ascending order. */
    ASC,

    /** Descending order. */
    DESC;

    /**
     * Resolves a direction from user supplied text. Blank text defaults to {@link #ASC}.
     * Besides the enum names, the common aliases {@code ascending}, {@code descending},
     * {@code up} and {@code down} are accepted.
     *
     * @param text the text to resolve
     * @return the direction, never {@code null}
     * @throws IllegalArgumentException when the text is not a known direction
     */
    public static Direction from(String text) {
        if (text == null || text.trim().isEmpty()) {
            return ASC;
        }
        String value = text.trim().toUpperCase(Locale.ROOT);
        switch (value) {
            case "ASC":
            case "ASCENDING":
            case "UP":
                return ASC;
            case "DESC":
            case "DESCENDING":
            case "DOWN":
                return DESC;
            default:
                throw new IllegalArgumentException("Unsupported sort direction: " + text);
        }
    }

    /**
     * Returns whether this direction is ascending.
     * @return {@code true} for {@link #ASC}
     */
    public boolean isAscending() {
        return this == ASC;
    }
}
