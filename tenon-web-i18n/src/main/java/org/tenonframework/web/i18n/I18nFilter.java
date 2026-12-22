package org.tenonframework.web.i18n;

import com.google.inject.Inject;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.filter.RequestFilter;

import java.util.Locale;

/**
 * Request filter that resolves the request locale and attaches it to the request.
 *
 * <p>The resolved locale is stored under {@link I18nAttributes#LOCALE} and, by default, written
 * to the {@code Content-Language} response header. Controllers can inject {@link MessageSource}
 * and call {@code getMessage(key, args)} to resolve a message for the active locale.</p>
 *
 * @author Tang
 */
public final class I18nFilter implements RequestFilter {

    private static final String CONTENT_LANGUAGE = "Content-Language";

    private final MessageSource messageSource;

    /**
     * Creates the filter with the container-managed message source.
     * @param messageSource the message source
     */
    @Inject
    public I18nFilter(MessageSource messageSource) {
        this.messageSource = messageSource == null
                ? new DefaultMessageSource(new I18nConfiguration()) : messageSource;
    }

    /**
     * Creates the filter with an explicit message source. Useful for tests.
     * @param messageSource the message source
     */
    public I18nFilter(DefaultMessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @Override
    public boolean matches(Request request) {
        return messageSource.getConfiguration().isEnabled();
    }

    @Override
    public boolean filter(Context context) {
        Request request = context.request();
        Response response = context.response();
        Locale locale = messageSource.resolveLocale(request);
        request.setAttribute(I18nAttributes.LOCALE, locale);
        if (messageSource.getConfiguration().isWriteContentLanguage()) {
            response.header(CONTENT_LANGUAGE, locale.toLanguageTag());
        }
        return true;
    }

    @Override
    public int order() {
        return Integer.MIN_VALUE + 1; // After CORS, before routing and interceptors.
    }

    /**
     * Returns the message source used by this filter.
     * @return the message source
     */
    public MessageSource getMessageSource() {
        return messageSource;
    }
}
