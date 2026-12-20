package org.tenonframework.core.tool;

/**
 * Static string helpers used throughout the framework.
 *
 * @author Tang
 */
public final class StringUtils {

    /**
     * Creates a new StringUtils.
     */
    private StringUtils() {
    }

    /**
     * Checks whether the given string contains non-whitespace characters.
     * @param str the str
     * @return the result
     */
    public static boolean hasText(String str) {
        return str != null && !str.trim().isEmpty();
    }

    /**
     * Checks whether the given string is null or empty.
     * @param str the str
     * @return the result
     */
    public static boolean isEmpty(String str) {
        return str == null || str.isEmpty();
    }

    /**
     * Converts the first character of the given string to lower case.
     * @param str the str
     * @return the result
     */
    public static String lowerFirst(String str) {
        if (isEmpty(str)) {
            return str;
        }
        char[] chars = str.toCharArray();
        chars[0] = Character.toLowerCase(chars[0]);
        return new String(chars);
    }

    /**
     * Normalizes a path by collapsing duplicate slashes.
     * @param path the path
     * @return the result
     */
    public static String cleanPath(String path) {
        if (isEmpty(path)) {
            return "/";
        }
        String[] parts = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                sb.append('/').append(part);
            }
        }
        return sb.length() == 0 ? "/" : sb.toString();
    }
}
