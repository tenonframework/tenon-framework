package org.tenonframework.web.i18n;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;

import java.text.MessageFormat;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Default {@link MessageSource} backed by YAML message bundles.
 *
 * <p>An explicit {@code @Bean} of {@link I18nConfiguration} is preferred over {@code config.yml},
 * matching the behavior of the CORS module.</p>
 *
 * @author Tang
 */
public final class DefaultMessageSource implements MessageSource {

    private final I18nConfiguration configuration;
    private final LocaleResolver localeResolver;
    private final Map<Locale, Map<String, String>> messages = new LinkedHashMap<>();

    /**
     * Creates a message source, discovering an optional {@code @Bean} configuration first.
     * @param injector the injector used to discover a user-provided configuration
     */
    @Inject
    public DefaultMessageSource(Injector injector) {
        this(resolveConfiguration(injector));
    }

    /**
     * Creates a message source with an explicit configuration.
     * @param configuration the i18n configuration
     */
    public DefaultMessageSource(I18nConfiguration configuration) {
        this.configuration = configuration == null ? new I18nConfiguration() : configuration;
        this.localeResolver = new DefaultLocaleResolver(this.configuration);
        this.configuration.getMessages().forEach((locale, bundle) ->
                messages.put(locale, new LinkedHashMap<>(bundle)));
    }

    @Override
    public String getMessage(String key, Object... arguments) {
        return getMessage(currentLocale(), key, arguments);
    }

    @Override
    public String getMessage(Locale locale, String key, Object... arguments) {
        if (key == null) {
            return null;
        }
        Locale target = locale == null ? configuration.getDefaultLocale() : locale;
        String pattern = findPattern(target, key);
        if (pattern == null) {
            return key;
        }
        Object[] args = arguments == null ? new Object[0] : arguments;
        return new MessageFormat(pattern, target).format(args);
    }

    @Override
    public String getMessagePattern(Locale locale, String key) {
        if (key == null) {
            return null;
        }
        Locale target = locale == null ? configuration.getDefaultLocale() : locale;
        String pattern = findPattern(target, key);
        return pattern == null ? key : pattern;
    }

    @Override
    public Locale resolveLocale(Request request) {
        return localeResolver.resolve(request);
    }

    @Override
    public Locale currentLocale() {
        try {
            Context context = Context.current();
            Object attribute = context.request().attribute(I18nAttributes.LOCALE);
            if (attribute instanceof Locale) {
                return (Locale) attribute;
            }
        } catch (IllegalStateException ignored) {
            // No active request; fall back to the configured default locale.
        }
        return configuration.getDefaultLocale();
    }

    @Override
    public I18nConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Returns an unmodifiable view of the loaded message bundles.
     * @return the bundles
     */
    public Map<Locale, Map<String, String>> getMessages() {
        Map<Locale, Map<String, String>> copy = new LinkedHashMap<>();
        messages.forEach((locale, bundle) -> copy.put(locale, Collections.unmodifiableMap(bundle)));
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Finds a pattern for the requested locale, trying language-only and default fallbacks.
     * @param locale the requested locale
     * @param key the message key
     * @return the pattern, or {@code null} when absent
     */
    private String findPattern(Locale locale, String key) {
        String exact = lookup(locale, key);
        if (exact != null) {
            return exact;
        }
        Locale languageOnly = new Locale(locale.getLanguage());
        String language = lookup(languageOnly, key);
        if (language != null) {
            return language;
        }
        if (configuration.isFallbackToDefault() && !configuration.getDefaultLocale().equals(locale)) {
            return lookup(configuration.getDefaultLocale(), key);
        }
        return null;
    }

    private String lookup(Locale locale, String key) {
        Map<String, String> bundle = messages.get(locale);
        return bundle == null ? null : bundle.get(key);
    }

    private static I18nConfiguration resolveConfiguration(Injector injector) {
        if (injector == null) {
            return I18nConfigLoader.load();
        }
        Binding<I18nConfiguration> binding =
                injector.getExistingBinding(Key.get(I18nConfiguration.class));
        return binding != null ? binding.getProvider().get() : I18nConfigLoader.load();
    }
}
