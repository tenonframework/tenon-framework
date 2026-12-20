package org.tenonframework.core.source;

import java.io.IOException;
import java.io.InputStream;

/**
 * Abstraction over a readable resource with existence checks and a description.
 *
 * @author Tang
 */
public interface Resource {

    /**
     * Returns a human-readable description of this resource.
     * @return the result
     */
    String getDescription();

    /**
     * Opens an input stream for the underlying resource.
     * @return the result
     * @throws IOException if the resource cannot be accessed
     */
    InputStream getInputStream() throws IOException;

    /**
     * Checks whether the underlying resource exists.
     * @return the result
     */
    boolean exists();
}
