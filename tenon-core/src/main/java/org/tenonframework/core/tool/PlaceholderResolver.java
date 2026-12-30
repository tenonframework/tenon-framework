package org.tenonframework.core.tool;

import org.tenonframework.core.thread.ThreadValue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Resolves {@code ${key}} and {@code ${key:defaultValue}} placeholders in text and configuration maps.
 *
 * <p>Values are looked up from the supplied callback. A lookup callback normally checks system
 * properties, environment variables and values declared in the same configuration file. Placeholders
 * are resolved recursively, so a value may reference another placeholder. When a key is absent and
 * no default is declared, the original placeholder text is preserved.</p>
 *
 * <p>{@link #resolveConfig(Map)} additionally applies implicit same-name overrides: every scalar
 * leaf in the configuration map can be replaced by an explicit override property, command line
 * argument, system property or environment variable using its dotted path, with dots and dashes
 * normalized to underscores for command line and environment variable names. Explicit override
 * properties have the highest priority, followed by command line values. Explicit override
 * properties are scoped to the current thread or structured scope, so concurrent tests cannot
 * clear each other's overrides.</p>
 *
 * @author Tang
 */
public final class PlaceholderResolver {

    /**
     * Supplies a value for a placeholder key.
     */
    public interface Lookup {

        /**
         * Returns the value bound to the given key, or {@code null} when the key is unknown.
         * @param key the placeholder key
         * @return the bound value or {@code null}
         */
        String lookup(String key);
    }

    private static final String PREFIX = "${";
    private static final char SUFFIX = '}';

    private static volatile Map<String, String> commandLine = Collections.emptyMap();
    private static volatile Map<String, String> commandLineNormalized = Collections.emptyMap();
    private static final ThreadValue<PropertySource> OVERRIDE_SOURCE = ThreadValue.newInstance();
    private static final ThreadValue<Deque<PropertySource>> OVERRIDE_STACK =
            ThreadValue.withInitial(ArrayDeque::new);

    /**
     * Prevents instantiation of this utility class.
     */
    private PlaceholderResolver() {
    }

    /**
     * Parses and registers main method arguments as a high-priority property source.
     * Supported forms are {@code --key=value}, {@code --key value}, {@code -Dkey=value},
     * {@code -Dkey value} and {@code key=value}. A key without a value is treated as {@code true}.
     * @param args the main method arguments, may be {@code null}
     */
    public static synchronized void setCommandLineArguments(String[] args) {
        ParsedArguments parsed = parseArguments(args);
        commandLine = Collections.unmodifiableMap(new LinkedHashMap<>(parsed.values));
        commandLineNormalized = Collections.unmodifiableMap(new LinkedHashMap<>(parsed.normalized));
    }

    /**
     * Registers explicit override properties as the highest-priority property source.
     * The supported forms are identical to main method arguments, so {@code key=value} is
     * recommended for annotations. A key without a value is treated as {@code true}.
     * @param properties the properties, may be {@code null}
     */
    public static void setOverrideProperties(String... properties) {
        setOverrideProperties(parseArguments(properties));
    }

    /**
     * Registers explicit override properties from a map as the highest-priority property source.
     * @param properties the properties, may be {@code null}
     */
    public static void setOverrideProperties(Map<String, String> properties) {
        Map<String, String> raw = new LinkedHashMap<>();
        Map<String, String> normalized = new LinkedHashMap<>();
        if (properties != null) {
            for (Map.Entry<String, String> entry : properties.entrySet()) {
                String key = entry.getKey();
                if (key == null || key.trim().isEmpty()) {
                    continue;
                }
                key = key.trim();
                String value = entry.getValue() == null ? "true" : entry.getValue();
                raw.put(key, value);
                normalized.put(normalizeKey(key), value);
            }
        }
        pushOverride(new PropertySource(
                Collections.unmodifiableMap(raw), Collections.unmodifiableMap(normalized)));
    }

    /**
     * Restores the override property source that was active before the last registration.
     */
    public static void clearOverrideProperties() {
        Deque<PropertySource> stack = OVERRIDE_STACK.get();
        PropertySource previous = stack.isEmpty() ? PropertySource.EMPTY : stack.pop();
        if (stack.isEmpty()) {
            OVERRIDE_STACK.remove();
            OVERRIDE_SOURCE.remove();
        } else {
            OVERRIDE_SOURCE.set(previous);
        }
    }

    /**
     * Returns the currently registered explicit override properties for this scope or thread.
     * @return an unmodifiable map of override values
     */
    public static Map<String, String> getOverrideProperties() {
        return currentOverride().values;
    }

    private static void setOverrideProperties(ParsedArguments parsed) {
        pushOverride(new PropertySource(
                Collections.unmodifiableMap(new LinkedHashMap<>(parsed.values)),
                Collections.unmodifiableMap(new LinkedHashMap<>(parsed.normalized))));
    }

    private static void pushOverride(PropertySource source) {
        OVERRIDE_STACK.get().push(currentOverride());
        OVERRIDE_SOURCE.set(source);
    }

    private static PropertySource currentOverride() {
        PropertySource source = OVERRIDE_SOURCE.get();
        return source == null ? PropertySource.EMPTY : source;
    }

    /**
     * Returns the registered command line arguments keyed by their original names.
     * @return an unmodifiable map of command line values
     */
    public static Map<String, String> getCommandLineArguments() {
        return commandLine;
    }

    /**
     * Resolves all placeholders in the given text.
     * @param text the text, may be {@code null}
     * @param lookup the value lookup callback
     * @return the resolved text
     */
    public static String resolve(String text, Lookup lookup) {
        return resolve(text, lookup, new LinkedHashSet<>());
    }

    /**
     * Resolves all string values in the given map, preserving the map order and structure.
     * Nested maps and lists are resolved recursively; non-string values are returned unchanged.
     * @param source the source map
     * @param lookup the value lookup callback
     * @return a new map with resolved values
     */
    public static Map<String, Object> resolveValues(Map<?, ?> source, Lookup lookup) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source == null) {
            return result;
        }
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            result.put(String.valueOf(entry.getKey()), resolveValue(entry.getValue(), lookup));
        }
        return result;
    }

    /**
     * Flattens a configuration map into dotted property keys. Scalar values are converted to strings;
     * null leaves are represented by empty strings so they can still be resolved or overridden.
     * @param source the source map
     * @return the flattened property map
     */
    public static Map<String, String> flatten(Map<?, ?> source) {
        Map<String, String> result = new LinkedHashMap<>();
        if (source == null) {
            return result;
        }
        flattenMap(source, "", result);
        return result;
    }

    /**
     * Resolves placeholders and applies implicit same-name overrides in one step.
     * @param source the parsed configuration map
     * @return a new map with overrides and placeholders resolved
     */
    public static Map<String, Object> resolveConfig(Map<?, ?> source) {
        Map<String, String> declared = flatten(source);
        Map<String, String> overrides = externalOverrides(declared);
        Map<String, Object> overridden = applyOverrides(source, overrides);
        Map<String, String> values = flatten(overridden);
        return resolveValues(overridden, defaultLookup(values));
    }

    /**
     * Returns an external value for the given key. Command line arguments are checked first,
     * followed by system properties and environment variables. Both the exact key and the
     * normalized key are checked at each level.
     * @param key the configuration key
     * @return the external value, or {@code null} when absent
     */
    public static String externalValue(String key) {
        if (key == null) {
            return null;
        }
        String normalizedKey = normalizeKey(key);

        PropertySource override = currentOverride();
        String value = override.values.get(key);
        if (value != null) {
            return value;
        }
        value = override.normalized.get(normalizedKey);
        if (value != null) {
            return value;
        }

        value = commandLine.get(key);
        if (value != null) {
            return value;
        }
        value = commandLineNormalized.get(normalizedKey);
        if (value != null) {
            return value;
        }

        value = System.getProperty(key);
        if (value != null) {
            return value;
        }
        value = System.getProperty(normalizedKey);
        if (value != null) {
            return value;
        }

        value = System.getenv(key);
        if (value != null) {
            return value;
        }
        return System.getenv(normalizedKey);
    }

    /**
     * Collects external values for all scalar leaves declared in the configuration map.
     * @param configValues flattened configuration values
     * @return the external overrides keyed by dotted configuration path
     */
    public static Map<String, String> externalOverrides(Map<String, String> configValues) {
        Map<String, String> result = new LinkedHashMap<>();
        if (configValues == null) {
            return result;
        }
        for (String key : configValues.keySet()) {
            String value = externalValue(key);
            if (value != null) {
                result.put(key, value);
            }
        }
        return result;
    }

    /**
     * Applies external overrides to scalar leaves of the given configuration map. Values are
     * converted back to the type of the original leaf when possible.
     * @param source the source map
     * @param overrides the overrides keyed by dotted configuration path
     * @return a new map with overrides applied
     */
    public static Map<String, Object> applyOverrides(Map<?, ?> source, Map<String, String> overrides) {
        return applyOverrides(source, "", overrides);
    }

    /**
     * Creates a lookup callback with the conventional priority: command line arguments, system
     * properties, environment variables, and finally values from the configuration map.
     * @param values values declared in the configuration file
     * @return the lookup callback
     */
    public static Lookup defaultLookup(Map<String, String> values) {
        return key -> {
            String value = externalValue(key);
            return value != null ? value : (values == null ? null : values.get(key));
        };
    }

    /**
     * Converts a dotted or dashed property key to the conventional environment variable name.
     * @param key the property key
     * @return the normalized key, or {@code null} when the key is {@code null}
     */
    public static String normalizeKey(String key) {
        if (key == null) {
            return null;
        }
        return key.replace('.', '_').replace('-', '_').toUpperCase(Locale.ROOT);
    }

    private static ParsedArguments parseArguments(String[] args) {
        Map<String, String> raw = new LinkedHashMap<>();
        Map<String, String> normalized = new LinkedHashMap<>();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg == null || arg.trim().isEmpty()) {
                    continue;
                }
                String key = null;
                String value = null;
                if (arg.startsWith("--")) {
                    String body = arg.substring(2);
                    int equals = body.indexOf('=');
                    if (equals >= 0) {
                        key = body.substring(0, equals);
                        value = body.substring(equals + 1);
                    } else {
                        key = body;
                        value = nextArgumentValue(args, i);
                        if (value != null) {
                            i++;
                        }
                    }
                } else if (arg.startsWith("-D")) {
                    String body = arg.substring(2);
                    int equals = body.indexOf('=');
                    if (equals >= 0) {
                        key = body.substring(0, equals);
                        value = body.substring(equals + 1);
                    } else {
                        key = body;
                        value = nextArgumentValue(args, i);
                        if (value != null) {
                            i++;
                        }
                    }
                } else {
                    int equals = arg.indexOf('=');
                    if (equals > 0) {
                        key = arg.substring(0, equals);
                        value = arg.substring(equals + 1);
                    }
                }
                if (key == null || key.trim().isEmpty()) {
                    continue;
                }
                key = key.trim();
                if (value == null) {
                    value = "true";
                }
                raw.put(key, value);
                normalized.put(normalizeKey(key), value);
            }
        }
        return new ParsedArguments(raw, normalized);
    }

    private static String nextArgumentValue(String[] args, int index) {
        if (index + 1 >= args.length) {
            return null;
        }
        String next = args[index + 1];
        if (next == null || next.startsWith("--") || next.startsWith("-D")) {
            return null;
        }
        return next;
    }

    private static String resolve(String text, Lookup lookup, Set<String> resolving) {
        if (text == null || text.indexOf(PREFIX) < 0) {
            return text;
        }
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        while (cursor < text.length()) {
            int start = text.indexOf(PREFIX, cursor);
            if (start < 0) {
                result.append(text, cursor, text.length());
                break;
            }
            result.append(text, cursor, start);
            int end = findClosingBrace(text, start + PREFIX.length());
            if (end < 0) {
                result.append(text, start, text.length());
                break;
            }
            String expression = text.substring(start + PREFIX.length(), end);
            result.append(resolveExpression(expression, lookup, resolving));
            cursor = end + 1;
        }
        return result.toString();
    }

    private static String resolveExpression(String expression, Lookup lookup, Set<String> resolving) {
        int colon = expression.indexOf(':');
        String key = (colon >= 0 ? expression.substring(0, colon) : expression).trim();
        String defaultValue = colon >= 0 ? expression.substring(colon + 1) : null;
        String original = PREFIX + expression + SUFFIX;
        if (key.isEmpty() || resolving.contains(key)) {
            return original;
        }
        String value = lookup == null ? null : lookup.lookup(key);
        resolving.add(key);
        try {
            if (value != null) {
                return resolve(value, lookup, resolving);
            }
            return defaultValue == null ? original : resolve(defaultValue, lookup, resolving);
        } finally {
            resolving.remove(key);
        }
    }

    private static int findClosingBrace(String text, int start) {
        int depth = 1;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == SUFFIX) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static Object resolveValue(Object value, Lookup lookup) {
        if (value instanceof String) {
            return resolve((String) value, lookup);
        }
        if (value instanceof Map) {
            return resolveValues((Map<?, ?>) value, lookup);
        }
        if (value instanceof List) {
            List<?> source = (List<?>) value;
            List<Object> result = new ArrayList<>(source.size());
            for (Object item : source) {
                result.add(resolveValue(item, lookup));
            }
            return result;
        }
        return value;
    }

    private static Map<String, Object> applyOverrides(Map<?, ?> source, String prefix,
                                                       Map<String, String> overrides) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source == null) {
            return result;
        }
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            Object value = entry.getValue();
            if (value instanceof Map) {
                result.put(key, applyOverrides((Map<?, ?>) value, path, overrides));
            } else if (value instanceof List) {
                result.put(key, applyOverridesToList((List<?>) value, path, overrides));
            } else if (overrides != null && overrides.containsKey(path)) {
                result.put(key, convertOverride(overrides.get(path), value));
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    private static List<Object> applyOverridesToList(List<?> source, String prefix,
                                                      Map<String, String> overrides) {
        List<Object> result = new ArrayList<>(source.size());
        int index = 0;
        for (Object item : source) {
            String path = prefix + "[" + index++ + "]";
            if (item instanceof Map) {
                result.add(applyOverrides((Map<?, ?>) item, path, overrides));
            } else if (item instanceof List) {
                result.add(applyOverridesToList((List<?>) item, path, overrides));
            } else if (overrides != null && overrides.containsKey(path)) {
                result.add(convertOverride(overrides.get(path), item));
            } else {
                result.add(item);
            }
        }
        return result;
    }

    private static Object convertOverride(String text, Object original) {
        if (text == null) {
            return original;
        }
        if (original == null || original instanceof String) {
            return text;
        }
        String value = text.trim();
        try {
            if (original instanceof Boolean) {
                return Boolean.valueOf(value);
            }
            if (original instanceof Integer) {
                return Integer.valueOf(value);
            }
            if (original instanceof Long) {
                return Long.valueOf(value);
            }
            if (original instanceof Short) {
                return Short.valueOf(value);
            }
            if (original instanceof Byte) {
                return Byte.valueOf(value);
            }
            if (original instanceof Double) {
                return Double.valueOf(value);
            }
            if (original instanceof Float) {
                return Float.valueOf(value);
            }
            if (original instanceof BigInteger) {
                return new BigInteger(value);
            }
            if (original instanceof BigDecimal) {
                return new BigDecimal(value);
            }
        } catch (NumberFormatException ignored) {
            return text;
        }
        return text;
    }

    private static void flattenMap(Map<?, ?> map, String prefix, Map<String, String> result) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = prefix.isEmpty()
                    ? String.valueOf(entry.getKey())
                    : prefix + "." + entry.getKey();
            Object value = entry.getValue();
            if (value instanceof Map) {
                flattenMap((Map<?, ?>) value, key, result);
            } else if (value instanceof List) {
                flattenList((List<?>) value, key, result);
            } else {
                result.put(key, value == null ? "" : String.valueOf(value));
            }
        }
    }

    private static void flattenList(List<?> list, String prefix, Map<String, String> result) {
        int index = 0;
        for (Object item : list) {
            String key = prefix + "[" + index++ + "]";
            if (item instanceof Map) {
                flattenMap((Map<?, ?>) item, key, result);
            } else if (item instanceof List) {
                flattenList((List<?>) item, key, result);
            } else {
                result.put(key, item == null ? "" : String.valueOf(item));
            }
        }
    }

    /**
     * Holds a pair of property maps keyed by original and normalized names.
     */
    private static final class PropertySource {

        private static final PropertySource EMPTY = new PropertySource(
                Collections.emptyMap(), Collections.emptyMap());

        private final Map<String, String> values;
        private final Map<String, String> normalized;

        private PropertySource(Map<String, String> values, Map<String, String> normalized) {
            this.values = values;
            this.normalized = normalized;
        }
    }

    /**
     * Holds the result of parsing command-line style arguments.
     */
    private static final class ParsedArguments {

        private final Map<String, String> values;
        private final Map<String, String> normalized;

        private ParsedArguments(Map<String, String> values, Map<String, String> normalized) {
            this.values = values;
            this.normalized = normalized;
        }
    }
}
