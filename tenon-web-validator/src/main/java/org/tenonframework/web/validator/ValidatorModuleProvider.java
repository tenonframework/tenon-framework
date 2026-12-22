package org.tenonframework.web.validator;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates JSR-303 validation when this module is on the classpath.
 *
 * @author Tang
 */
public final class ValidatorModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the validator module
     */
    @Override
    public Module getModule() {
        return new ValidatorModule();
    }

    /**
     * Returns the provider order. Validation runs after i18n so its message source is available.
     * @return the order
     */
    @Override
    public int order() {
        return 52;
    }
}
