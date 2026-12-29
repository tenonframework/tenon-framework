package org.tenonframework.plugin;

/**
 * Runtime exception thrown for plugin loading, lifecycle and invocation failures.
 *
 * @author Tang
 */
public class PluginException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a message.
     * @param message the detail message
     */
    public PluginException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a message and cause.
     * @param message the detail message
     * @param cause the underlying cause
     */
    public PluginException(String message, Throwable cause) {
        super(message, cause);
    }
}
