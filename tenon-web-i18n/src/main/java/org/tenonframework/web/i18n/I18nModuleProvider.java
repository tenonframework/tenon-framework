package org.tenonframework.web.i18n;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates i18n support when this module is on the classpath.
 *
 * @author Tang
 */
public final class I18nModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the i18n module
     */
    @Override
    public Module getModule() {
        return new I18nModule();
    }

    /**
     * Returns the provider order. I18n runs just after CORS.
     * @return the order
     */
    @Override
    public int order() {
        return 51;
    }
}
