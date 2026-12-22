package org.tenonframework.web.validator;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.i18n.MessageSource;

import jakarta.validation.MessageInterpolator;
import java.util.Locale;

/**
 * A Bean Validation {@link MessageInterpolator} that resolves message templates through the
 * Tenon {@link MessageSource} before falling back to the provider's default interpolator.
 *
 * <p>Constraint annotations normally declare messages such as
 * {@code @NotBlank(message = "{user.name.notblank}")}. The braces are stripped and the key is
 * looked up in the current request locale via {@code MessageSource}. When a Tenon message is
 * found (the resolved value differs from the key), it is returned directly. Otherwise the
 * default interpolator handles the template, which keeps standard keys such as
 * {@code {jakarta.validation.constraints.NotBlank.message}} and {@code ValidationMessages.properties}
 * working, including any {@code {min}} / {@code {max}} variables.</p>
 *
 * @author Tang
 */
public final class I18nMessageInterpolator implements MessageInterpolator {

    private static final Log LOG = LogFactory.getLog(I18nMessageInterpolator.class);

    private final MessageInterpolator delegate;
    private final MessageSource messageSource;

    /**
     * Creates an interpolator wrapping the given provider default.
     * @param delegate the provider default interpolator
     * @param messageSource the Tenon message source, may be {@code null}
     */
    public I18nMessageInterpolator(MessageInterpolator delegate, MessageSource messageSource) {
        this.delegate = delegate;
        this.messageSource = messageSource;
    }

    @Override
    public String interpolate(String messageTemplate, Context context) {
        Locale locale = currentLocale();
        String effective = resolveTenon(messageTemplate, locale);
        return delegate.interpolate(effective == null ? messageTemplate : effective, context);
    }

    @Override
    public String interpolate(String messageTemplate, Context context, Locale locale) {
        Locale effective = locale != null ? locale : currentLocale();
        String resolved = resolveTenon(messageTemplate, effective);
        return delegate.interpolate(resolved == null ? messageTemplate : resolved, context, locale);
    }

    /**
     * Returns a Tenon-resolved message for a single {@code {key}} template, or {@code null} when
     * the template is not a simple key or no message is configured for it.
     */
    private String resolveTenon(String template, Locale locale) {
        if (messageSource == null || template == null) {
            return null;
        }
        String trimmed = template.trim();
        if (trimmed.length() < 3 || trimmed.charAt(0) != '{'
                || trimmed.charAt(trimmed.length() - 1) != '}') {
            return null;
        }
        String key = trimmed.substring(1, trimmed.length() - 1).trim();
        if (key.isEmpty()) {
            return null;
        }
        try {
            // Use the raw pattern so Bean Validation variables such as {min}/{value} survive
            // for the provider's interpolator; getMessage() would run MessageFormat and fail.
            String pattern = messageSource.getMessagePattern(locale, key);
            // MessageSource returns the key itself when nothing is configured.
            return key.equals(pattern) ? null : pattern;
        } catch (RuntimeException e) {
            LOG.warn("Failed to resolve validation message key '" + key + "': " + e.getMessage());
            return null;
        }
    }

    private Locale currentLocale() {
        try {
            return messageSource == null ? null : messageSource.currentLocale();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
