package org.tenonframework.loader;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Class loader that exposes the application classes and library jars to the Tenon runtime.
 *
 * <p>The platform class loader is used as parent so that JDK modules resolve from the runtime
 * while all application and framework classes come from the classpath entries. Tenon's component
 * scanner, {@code ServiceLoader} SPI discovery and resource lookup all rely on the thread context
 * class loader, which {@link TenonLauncher} sets to this loader.</p>
 *
 * <p>Libraries can also be added after startup through {@link #addLibrary(Path)}; only classes
 * and resources that have not been loaded before become visible.</p>
 *
 * @author Tang
 */
public final class TenonClassLoader extends URLClassLoader {

    private final Set<Path> libraries = new LinkedHashSet<>();

    /**
     * Creates a class loader for the ordered classpath URLs.
     * @param urls classpath entries pointing to the classes directory and library jars
     */
    public TenonClassLoader(URL[] urls) {
        super(urls, createParent());
    }

    private static ClassLoader createParent() {
        ClassLoader launcherLoader = TenonLauncher.class.getClassLoader();
        return new ClassLoader(ClassLoader.getPlatformClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("org.tenonframework.loader.")) {
                    Class<?> type = launcherLoader.loadClass(name);
                    if (resolve) {
                        resolveClass(type);
                    }
                    return type;
                }
                return super.loadClass(name, resolve);
            }
        };
    }

    /**
     * Adds a jar file to this class loader at runtime.
     * @param jar path to an existing jar file
     * @return {@code true} when the jar was added, {@code false} when it was already present
     * @throws IOException if the jar path cannot be inspected or converted to a URL
     */
    public synchronized boolean addLibrary(Path jar) throws IOException {
        if (jar == null) {
            throw new IllegalArgumentException("Library path must not be null");
        }
        Path normalized = jar.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalized)) {
            throw new IOException("Library not found: " + normalized);
        }
        if (!normalized.getFileName().toString().endsWith(".jar")) {
            throw new IOException("Library is not a jar file: " + normalized);
        }
        if (!libraries.add(normalized)) {
            return false;
        }
        addURL(normalized.toUri().toURL());
        return true;
    }
}
