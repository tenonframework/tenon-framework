package org.tenonframework.web.i18n;

import org.tenonframework.web.Request;

import java.util.Locale;

/**
 * Resolves localized messages and the locale of the active request.
 *
 * <p>Implementations are container-managed singletons and can be injected into controllers and
 * services. {@link #getMessage(String, Object...)} uses the locale resolved for the current
 * request by {@link I18nFilter}, falling back to the configured default locale outside a
 * web request.</p>
 *
 * @author Tang
 */
public interface MessageSource {

    /**
     * Resolves a message using the locale of the current request.
     * @param key the message key
     * @param arguments values referenced by {@code {0}}, {@code {1}} and so on
     * @return the resolved message, or the key when it is not found
     */
    String getMessage(String key, Object... arguments);

    /**
     * Resolves a message using an explicit locale.
     * @param locale the locale
     * @param key the message key
     * @param arguments values referenced by {@code {0}}, {@code {1}} and so on
     * @return the resolved message, or the key when it is not found
     */
    String getMessage(Locale locale, String key, Object... arguments);

    /**
     * Resolves the locale for the given request.
     * @param request the request
     * @return the resolved locale
     */
    Locale resolveLocale(Request request);

    /**
     * Returns the locale attached to the current request, or the configured default.
     * @return the current locale
     */
    Locale currentLocale();

    /**
     * Returns the effective configuration used by this message source.
     * @return the configuration
     */
    I18nConfiguration getConfiguration();
}
