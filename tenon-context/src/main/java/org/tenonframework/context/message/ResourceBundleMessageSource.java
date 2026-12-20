package org.tenonframework.context.message;

import org.tenonframework.core.tool.Assert;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * MessageSource implementation backed by Java resource bundles.
 *
 * @author Tang
 */
public class ResourceBundleMessageSource implements MessageSource {

    private final String basename;

    /**
     * Creates a new ResourceBundleMessageSource.
     * @param basename the basename
     */
    public ResourceBundleMessageSource(String basename) {
        Assert.hasText(basename, "basename must not be empty");
        this.basename = basename;
    }

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param locale the locale
     * @return the result
     */
    @Override
    public String getMessage(String code, Object[] args, Locale locale) {
        ResourceBundle bundle = ResourceBundle.getBundle(basename, locale);
        String pattern = bundle.getString(code);
        return MessageFormat.format(pattern, args == null ? new Object[0] : args);
    }

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param defaultMessage the defaultMessage
     * @param locale the locale
     * @return the result
     */
    @Override
    public String getMessage(String code, Object[] args, String defaultMessage, Locale locale) {
        try {
            /**
             * Resolves a localized message for the given code and arguments.
             * @param code the code
             * @param args the args
             * @param locale the locale
             * @return the result
             */
            return getMessage(code, args, locale);
        } catch (RuntimeException e) {
            return defaultMessage;
        }
    }
}
