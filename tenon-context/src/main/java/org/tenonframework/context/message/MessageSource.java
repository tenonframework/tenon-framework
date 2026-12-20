package org.tenonframework.context.message;

import java.util.Locale;

/**
 * Strategy for resolving localized messages by code and locale.
 *
 * @author Tang
 */
public interface MessageSource {

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param locale the locale
     * @return the result
     */
    String getMessage(String code, Object[] args, Locale locale);

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param defaultMessage the defaultMessage
     * @param locale the locale
     * @return the result
     */
    String getMessage(String code, Object[] args, String defaultMessage, Locale locale);
}
