package org.tenonframework.loader;

import java.net.URL;
import java.net.URLClassLoader;

/**
 * Class loader that exposes the application classes and nested library jars to the Tenon runtime.
 *
 * <p>The platform class loader is used as parent so that JDK modules resolve from the runtime
 * while all application and framework classes come from the {@code BOOT-INF} classpath entries.
 * Tenon's component scanner, {@code ServiceLoader} SPI discovery and resource lookup all rely on
 * the thread context class loader, which {@link TenonLauncher} sets to this loader.</p>
 *
 * @author Tang
 */
public final class TenonClassLoader extends URLClassLoader {

    /**
     * Creates a class loader for the ordered classpath URLs.
     * @param urls classpath entries pointing to the classes directory and library jars
     */
    public TenonClassLoader(URL[] urls) {
        super(urls, ClassLoader.getPlatformClassLoader());
    }
}
