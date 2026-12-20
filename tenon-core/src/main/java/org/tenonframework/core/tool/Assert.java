package org.tenonframework.core.tool;

/**
 * Static assertion helpers for validating arguments and framework preconditions.
 *
 * @author Tang
 */
public final class Assert {

    /**
     * Creates a new Assert.
     */
    private Assert() {
    }

    /**
     * Asserts that the given object is not null.
     * @param obj the obj
     * @param message the message
     */
    public static void notNull(Object obj, String message) {
        if (obj == null) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Checks whether the given string contains non-whitespace characters.
     * @param text the text
     * @param message the message
     */
    public static void hasText(String text, String message) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Checks whether the true.
     * @param expression the expression
     * @param message the message
     */
    public static void isTrue(boolean expression, String message) {
        if (!expression) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Performs not Empty operations.
     * @param array the array
     * @param message the message
     */
    public static void notEmpty(Object[] array, String message) {
        if (array == null || array.length == 0) {
            throw new IllegalArgumentException(message);
        }
    }
}
