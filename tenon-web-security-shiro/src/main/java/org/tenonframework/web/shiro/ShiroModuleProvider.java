package org.tenonframework.web.shiro;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates Apache Shiro when this module is on the classpath.
 *
 * @author Tang
 */
public final class ShiroModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the Shiro module
     */
    @Override
    public Module getModule() {
        return new ShiroModule();
    }

    /**
     * Returns the provider order.
     * @return the order
     */
    @Override
    public int order() {
        return 54;
    }
}
