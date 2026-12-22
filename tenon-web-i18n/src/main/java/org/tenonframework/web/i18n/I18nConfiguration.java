package org.tenonframework.web.i18n;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Internationalization settings, normally created by {@link I18nConfigLoader} from the
 * {@code web.i18n} section of {@code config.yml}. An instance may also be declared as a
 * {@code @Bean} for programmatic configuration.
 *
 * @author Tang
 */
public final class I18nConfiguration {

    private boolean enabled = true;
    private Locale defaultLocale = Locale.forLanguageTag("zh-CN");
    private final Set<Locale> supportedLocales = new LinkedHashSet<>();
    private String localeParameter = "lang";
    private String localeHeader = "Accept-Language";
    private boolean writeContentLanguage = true;
    private boolean fallbackToDefault = true;
    private final List<String> resources = new ArrayList<>();
    private final Map<Locale, Map<String, String>> messages = new LinkedHashMap<>();

    /**
     * Creates a configuration with conventional defaults.
     */
    public I18nConfiguration() {
        supportedLocales.add(defaultLocale);
    }

    /**
     * Returns whether i18n handling is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables i18n handling.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public I18nConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the locale used when a request does not declare one.
     * @return the default locale
     */
    public Locale getDefaultLocale() {
        return defaultLocale;
    }

    /**
     * Sets the default locale from a language tag such as {@code zh-CN} or {@code en_US}.
     * @param tag the language tag
     * @return this configuration
     */
    public I18nConfiguration setDefaultLocale(String tag) {
        Locale locale = parseLocale(tag);
        return locale == null ? this : setDefaultLocale(locale);
    }

    /**
     * Sets the default locale.
     * @param locale the default locale
     * @return this configuration
     */
    public I18nConfiguration setDefaultLocale(Locale locale) {
        if (locale != null) {
            this.defaultLocale = locale;
            this.supportedLocales.add(locale);
        }
        return this;
    }

    /**
     * Returns the locales with explicit message bundles.
     * @return an unmodifiable view of the locales
     */
    public List<Locale> getSupportedLocales() {
        return Collections.unmodifiableList(new ArrayList<>(supportedLocales));
    }

    /**
     * Replaces the supported locales. The default locale is always retained.
     * @param locales the locales
     * @return this configuration
     */
    public I18nConfiguration setSupportedLocales(Locale... locales) {
        return setSupportedLocales(Arrays.asList(locales));
    }

    /**
     * Replaces the supported locales from language tags. The default locale is always retained.
     * @param tags the language tags
     * @return this configuration
     */
    public I18nConfiguration setSupportedLocales(String... tags) {
        Set<Locale> parsed = new LinkedHashSet<>();
        for (String tag : tags != null ? tags : new String[0]) {
            Locale locale = parseLocale(tag);
            if (locale != null) {
                parsed.add(locale);
            }
        }
        return setSupportedLocales(parsed);
    }

    /**
     * Replaces the supported locales. The default locale is always retained.
     * @param locales the locales
     * @return this configuration
     */
    public I18nConfiguration setSupportedLocales(Iterable<Locale> locales) {
        supportedLocales.clear();
        if (locales != null) {
            for (Locale locale : locales) {
                if (locale != null) {
                    supportedLocales.add(locale);
                }
            }
        }
        supportedLocales.add(defaultLocale);
        return this;
    }

    /**
     * Returns the query parameter used to override the request locale.
     * @return the parameter name, or {@code null} when disabled
     */
    public String getLocaleParameter() {
        return localeParameter;
    }

    /**
     * Sets the query parameter used to override the request locale.
     * @param localeParameter the parameter name, may be {@code null} to disable
     * @return this configuration
     */
    public I18nConfiguration setLocaleParameter(String localeParameter) {
        this.localeParameter = trimToNull(localeParameter);
        return this;
    }

    /**
     * Returns the header used to resolve the request locale.
     * @return the header name, or {@code null} when disabled
     */
    public String getLocaleHeader() {
        return localeHeader;
    }

    /**
     * Sets the header used to resolve the request locale.
     * @param localeHeader the header name, may be {@code null} to disable
     * @return this configuration
     */
    public I18nConfiguration setLocaleHeader(String localeHeader) {
        this.localeHeader = trimToNull(localeHeader);
        return this;
    }

    /**
     * Returns whether the resolved locale is written to the {@code Content-Language} header.
     * @return the result
     */
    public boolean isWriteContentLanguage() {
        return writeContentLanguage;
    }

    /**
     * Controls whether the resolved locale is written to the {@code Content-Language} header.
     * @param writeContentLanguage the flag
     * @return this configuration
     */
    public I18nConfiguration setWriteContentLanguage(boolean writeContentLanguage) {
        this.writeContentLanguage = writeContentLanguage;
        return this;
    }

    /**
     * Returns whether missing keys fall back to the default locale.
     * @return the result
     */
    public boolean isFallbackToDefault() {
        return fallbackToDefault;
    }

    /**
     * Controls whether missing keys fall back to the default locale.
     * @param fallbackToDefault the flag
     * @return this configuration
     */
    public I18nConfiguration setFallbackToDefault(boolean fallbackToDefault) {
        this.fallbackToDefault = fallbackToDefault;
        return this;
    }

    /**
     * Returns the configured message resource locations.
     * @return an unmodifiable view of the locations
     */
    public List<String> getResources() {
        return Collections.unmodifiableList(resources);
    }

    /**
     * Replaces the message resource locations, for example {@code classpath:i18n/messages.yml}.
     * @param resources the locations
     * @return this configuration
     */
    public I18nConfiguration setResources(String... resources) {
        return setResources(Arrays.asList(resources != null ? resources : new String[0]));
    }

    /**
     * Replaces the message resource locations.
     * @param resources the locations
     * @return this configuration
     */
    public I18nConfiguration setResources(Iterable<String> resources) {
        this.resources.clear();
        if (resources != null) {
            for (String resource : resources) {
                String value = trimToNull(resource);
                if (value != null) {
                    this.resources.add(value);
                }
            }
        }
        return this;
    }

    /**
     * Adds a message resource location.
     * @param resource the location
     * @return this configuration
     */
    public I18nConfiguration addResource(String resource) {
        String value = trimToNull(resource);
        if (value != null && !resources.contains(value)) {
            resources.add(value);
        }
        return this;
    }

    /**
     * Returns the messages grouped by locale.
     * @return an unmodifiable view of the messages
     */
    public Map<Locale, Map<String, String>> getMessages() {
        Map<Locale, Map<String, String>> copy = new LinkedHashMap<>();
        messages.forEach((locale, bundle) -> copy.put(locale, Collections.unmodifiableMap(bundle)));
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Replaces all messages for the given locale.
     * @param locale the locale
     * @param bundle the messages
     * @return this configuration
     */
    public I18nConfiguration setMessages(Locale locale, Map<String, String> bundle) {
        if (locale == null) {
            return this;
        }
        Map<String, String> copy = new LinkedHashMap<>();
        if (bundle != null) {
            bundle.forEach((key, value) -> {
                if (key != null && value != null) {
                    copy.put(key, value);
                }
            });
        }
        messages.put(locale, copy);
        supportedLocales.add(locale);
        return this;
    }

    /**
     * Adds or replaces one message for the given locale.
     * @param locale the locale
     * @param key the message key
     * @param value the message pattern
     * @return this configuration
     */
    public I18nConfiguration addMessage(Locale locale, String key, String value) {
        if (locale == null || key == null || value == null) {
            return this;
        }
        messages.computeIfAbsent(locale, ignored -> new LinkedHashMap<>()).put(key, value);
        supportedLocales.add(locale);
        return this;
    }

    /**
     * Parses a language tag such as {@code zh-CN} or {@code en_US}.
     * @param tag the tag
     * @return the locale, or {@code null} when the tag is blank
     */
    public static Locale parseLocale(String tag) {
        String value = trimToNull(tag);
        if (value == null) {
            return null;
        }
        return Locale.forLanguageTag(value.replace('_', '-'));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
