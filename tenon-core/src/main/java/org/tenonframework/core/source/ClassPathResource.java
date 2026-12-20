package org.tenonframework.core.source;

import org.tenonframework.core.tool.Assert;

import java.io.IOException;
import java.io.InputStream;

/**
 * Resource implementation that reads from the classpath via a ClassLoader.
 *
 * @author Tang
 */
public class ClassPathResource implements Resource {

    private final String path;
    private final ClassLoader classLoader;

    /**
     * Creates a new ClassPathResource.
     * @param path the path
     */
    public ClassPathResource(String path) {
        this(path, Thread.currentThread().getContextClassLoader());
    }

    /**
     * Creates a new ClassPathResource.
     * @param path the path
     * @param classLoader the classLoader
     */
    public ClassPathResource(String path, ClassLoader classLoader) {
        Assert.hasText(path, "path must not be empty");
        this.path = path.startsWith("/") ? path.substring(1) : path;
        this.classLoader = classLoader != null
                ? classLoader : ClassPathResource.class.getClassLoader();
    }

    /**
     * Opens an input stream for the underlying resource.
     * @return the result
     * @throws IOException if the operation fails
     */
    @Override
    public InputStream getInputStream() throws IOException {
        InputStream in = classLoader.getResourceAsStream(path);
        if (in == null) {
            throw new IOException("Resource not found: " + getDescription());
        }
        return in;
    }

    /**
     * Checks whether the underlying resource exists.
     * @return the result
     */
    @Override
    public boolean exists() {
        return classLoader.getResource(path) != null;
    }

    /**
     * Returns a human-readable description of this resource.
     * @return the result
     */
    @Override
    public String getDescription() {
        return "classpath:" + path;
    }
}
