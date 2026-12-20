package org.tenonframework.context.env;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Standard Environment implementation over system properties, environment variables, and custom property sources.
 *
 * @author Tang
 */
public class StandardEnvironment implements Environment {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)\\}");

    private final Map<String, String> custom = new HashMap<>();

    /**
     * Adds a property source to the environment.
     * @param source the source
     */
    public void addPropertySource(Map<String, String> source) {
        custom.putAll(source);
    }

    /**
     * Sets a single configuration property.
     * @param key the key
     * @param value the value
     */
    public void setProperty(String key, String value) {
        custom.put(key, value);
    }

    /**
     * Returns the value of a configuration property.
     * @param key the key
     * @return the result
     */
    @Override
    public String getProperty(String key) {
        String value = System.getProperty(key);
        if (value != null) {
            return value;
        }
        value = System.getenv(key);
        if (value != null) {
            return value;
        }
        return custom.get(key);
    }

    /**
     * Returns the value of a configuration property.
     * @param key the key
     * @param defaultValue the defaultValue
     * @return the result
     */
    @Override
    public String getProperty(String key, String defaultValue) {
        String value = getProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Resolves {@code ${...}} placeholders contained in the given text.
     * @param text the text
     * @return the result
     */
    @Override
    public String resolvePlaceholders(String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = getProperty(key);
            String replacement = value != null ? value : matcher.group(0);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
