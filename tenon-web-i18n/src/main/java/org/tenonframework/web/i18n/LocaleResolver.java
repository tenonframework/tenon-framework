package org.tenonframework.web.i18n;

import org.tenonframework.web.Request;

import java.util.Locale;

/**
 * Strategy for selecting the locale of an incoming request.
 *
 * @author Tang
 */
public interface LocaleResolver {

    /**
     * Resolves the locale for the given request.
     * @param request the request
     * @return the resolved locale
     */
    Locale resolve(Request request);
}
