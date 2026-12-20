package org.tenonframework.core.tool;

/**
 * Static helpers for parsing human-readable byte sizes.
 *
 * <p>Accepted forms include plain bytes ({@code 1024}), a number with a single-unit suffix
 * ({@code 1K}, {@code 1M}, {@code 1G}, {@code 1B}) and the common two-letter forms
 * ({@code 512KB}, {@code 1MB}, {@code 10GB}). Whitespace inside the text is ignored.</p>
 *
 * @author Tang
 */
public final class SizeUtils {

    /**
     * Creates a new SizeUtils.
     */
    private SizeUtils() {
    }

    /**
     * Parses a human-readable size such as {@code 1MB}, {@code 512KB} or {@code 0}.
     * @param text the size text
     * @return the size in bytes
     * @throws IllegalArgumentException when the text cannot be parsed
     */
    public static long parseSize(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Size must not be null");
        }
        String value = text.trim().replace(" ", "");
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Size must not be empty");
        }
        char unit = value.charAt(value.length() - 1);
        long multiplier = 1L;
        String number = value;
        if (Character.isLetter(unit)) {
            char previous = value.length() >= 2
                    ? Character.toUpperCase(value.charAt(value.length() - 2)) : 0;
            boolean doubleLetter = unit == 'B'
                    && (previous == 'K' || previous == 'M' || previous == 'G');
            number = value.substring(0, value.length() - (doubleLetter ? 2 : 1));
            char key = doubleLetter ? previous : Character.toUpperCase(unit);
            switch (key) {
                case 'B':
                    multiplier = 1L;
                    break;
                case 'K':
                    multiplier = 1024L;
                    break;
                case 'M':
                    multiplier = 1024L * 1024L;
                    break;
                case 'G':
                    multiplier = 1024L * 1024L * 1024L;
                    break;
                default:
                    throw new IllegalArgumentException("Unknown size unit: " + key);
            }
        }
        try {
            return Long.parseLong(number) * multiplier;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid size: " + text, e);
        }
    }
}
