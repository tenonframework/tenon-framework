package org.tenonframework.web.i18n;

import org.tenonframework.web.Request;

import java.util.List;
import java.util.Locale;

/**
 * Default locale resolution strategy. A query parameter takes precedence over a header, and
 * the first language range is used when the header is {@code Accept-Language}.
 *
 * @author Tang
 */
public final class DefaultLocaleResolver implements LocaleResolver {

    private final I18nConfiguration configuration;

    /**
     * Creates a resolver with the given configuration.
     * @param configuration the i18n configuration
     */
    public DefaultLocaleResolver(I18nConfiguration configuration) {
        this.configuration = configuration == null ? new I18nConfiguration() : configuration;
    }

    /**
     * Resolves the locale from the query parameter, locale header and default locale.
     * @param request the request
     * @return the resolved locale
     */
    @Override
    public Locale resolve(Request request) {
        if (request == null) {
            return configuration.getDefaultLocale();
        }
        String raw = firstNonBlank(
                read(request, configuration.getLocaleParameter()),
                read(request, configuration.getLocaleHeader()));
        Locale requested = parse(raw);
        if (requested == null) {
            return configuration.getDefaultLocale();
        }
        return closest(requested);
    }

    /**
     * Returns the closest configured locale for the requested locale.
     * @param requested the requested locale
     * @return the configured locale
     */
    private Locale closest(Locale requested) {
        List<Locale> supported = configuration.getSupportedLocales();
        for (Locale candidate : supported) {
            if (candidate.equals(requested)) {
                return candidate;
            }
        }
        for (Locale candidate : supported) {
            if (candidate.getLanguage().equalsIgnoreCase(requested.getLanguage())) {
                return candidate;
            }
        }
        return configuration.getDefaultLocale();
    }

    private static String read(Request request, String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        String value = request.query(name);
        if (value == null || value.trim().isEmpty()) {
            value = request.header(name);
        }
        return value;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.trim().isEmpty()) {
            return first.trim();
        }
        return second == null || second.trim().isEmpty() ? null : second.trim();
    }

    private static Locale parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = raw;
        int comma = value.indexOf(',');
        if (comma >= 0) {
            value = value.substring(0, comma);
        }
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon);
        }
        return I18nConfiguration.parseLocale(value.trim());
    }
}
