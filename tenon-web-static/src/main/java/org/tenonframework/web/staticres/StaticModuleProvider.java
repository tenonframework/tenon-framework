package org.tenonframework.web.staticres;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates static resource mapping when this module is on the
 * classpath.
 *
 * @author Tang
 */
public final class StaticModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the static module
     */
    @Override
    public Module getModule() {
        return new StaticModule();
    }

    /**
     * Returns the provider order.
     * @return the order
     */
    @Override
    public int order() {
        return 53;
    }
}
