package org.tenonframework.ioc.bind;

import com.google.inject.Module;

import java.util.ServiceLoader;

/**
 * SPI for contributing additional Guice modules to the Tenon container.
 *
 * <p>Implementations are discovered through {@link ServiceLoader} when the application
 * starts. This allows optional modules such as data access to register their own bindings
 * without the bootstrap module depending on them at compile time. Declare the fully
 * qualified implementation class in {@code META-INF/services/org.tenonframework.ioc.bind.TenonModuleProvider}.</p>
 *
 * @author Tang
 */
public interface TenonModuleProvider {

    /**
     * Returns the Guice module contributed by this provider.
     * @return the module
     */
    Module getModule();

    /**
     * Returns the provider order. Lower values are registered first.
     * @return the order
     */
    default int order() {
        return 0;
    }
}
