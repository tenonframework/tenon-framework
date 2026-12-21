package org.tenonframework.context.env;

/**
 * Access to configuration properties and placeholder resolution.
 *
 * @author Tang
 */
public interface Environment {

    /**
     * Returns the value of a configuration property.
     * @param key the key
     * @return the result
     */
    String getProperty(String key);

    /**
     * Returns the value of a configuration property.
     * @param key the key
     * @param defaultValue the defaultValue
     * @return the result
     */
    String getProperty(String key, String defaultValue);

    /**
     * Resolves {@code ${key}} and {@code ${key:defaultValue}} placeholders contained in the given text.
     * @param text the text
     * @return the result
     */
    String resolvePlaceholders(String text);
}
