package org.tenonframework.web.cors;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates CORS support when this module is on the classpath.
 *
 * @author Tang
 */
public final class CorsModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the CORS module
     */
    @Override
    public Module getModule() {
        return new CorsModule();
    }

    /**
     * Returns the provider order. CORS runs early so its configuration is visible to others.
     * @return the order
     */
    @Override
    public int order() {
        return 50;
    }
}
