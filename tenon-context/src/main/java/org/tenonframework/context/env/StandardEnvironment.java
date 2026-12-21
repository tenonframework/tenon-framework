package org.tenonframework.context.env;

import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.HashMap;
import java.util.Map;

/**
 * Standard Environment implementation over system properties, environment variables, and custom property sources.
 *
 * @author Tang
 */
public class StandardEnvironment implements Environment {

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
        if (key == null) {
            return null;
        }
        String value = PlaceholderResolver.externalValue(key);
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
     * Resolves {@code ${...}} placeholders contained in the given text. Both {@code ${key}} and
     * {@code ${key:defaultValue}} forms are supported.
     * @param text the text
     * @return the result
     */
    @Override
    public String resolvePlaceholders(String text) {
        return PlaceholderResolver.resolve(text, this::getProperty);
    }
}
