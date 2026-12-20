package org.tenonframework.core.log;

import org.slf4j.LoggerFactory;

/**
 * Factory that creates Log instances through the configured logging backend.
 *
 * @author Tang
 */
public final class LogFactory {

    /**
     * Creates a new LogFactory.
     */
    private LogFactory() {
    }

    /**
     * Returns a logger for the given class or name.
     * @param clazz the clazz
     * @return the result
     */
    public static Log getLog(Class<?> clazz) {
        return new Slf4jLog(LoggerFactory.getLogger(clazz));
    }

    /**
     * Returns a logger for the given class or name.
     * @param name the name
     * @return the result
     */
    public static Log getLog(String name) {
        return new Slf4jLog(LoggerFactory.getLogger(name));
    }
}
