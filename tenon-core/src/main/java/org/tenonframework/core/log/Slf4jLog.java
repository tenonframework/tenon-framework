package org.tenonframework.core.log;

import org.slf4j.Logger;

/**
 * Log implementation delegating to an SLF4J logger.
 *
 * @author Tang
 */
public class Slf4jLog implements Log {

    private final Logger delegate;

    /**
     * Creates a new Slf4jLog.
     * @param delegate the delegate
     */
    public Slf4jLog(Logger delegate) {
        this.delegate = delegate;
    }

    /**
     * Logs a trace-level message.
     * @param msg the msg
     */
    @Override
    public void trace(String msg) {
        delegate.trace(msg);
    }

    /**
     * Logs a debug-level message.
     * @param msg the msg
     */
    @Override
    public void debug(String msg) {
        delegate.debug(msg);
    }

    /**
     * Logs an info-level message.
     * @param msg the msg
     */
    @Override
    public void info(String msg) {
        delegate.info(msg);
    }

    /**
     * Logs a warn-level message.
     * @param msg the msg
     */
    @Override
    public void warn(String msg) {
        delegate.warn(msg);
    }

    /**
     * Logs a warn-level message.
     * @param msg the msg
     * @param t the t
     */
    @Override
    public void warn(String msg, Throwable t) {
        delegate.warn(msg, t);
    }

    /**
     * Logs an error-level message.
     * @param msg the msg
     */
    @Override
    public void error(String msg) {
        delegate.error(msg);
    }

    /**
     * Logs an error-level message.
     * @param msg the msg
     * @param t the t
     */
    @Override
    public void error(String msg, Throwable t) {
        delegate.error(msg, t);
    }

    /**
     * Returns whether debug logging is enabled.
     * @return the result
     */
    @Override
    public boolean isDebugEnabled() {
        return delegate.isDebugEnabled();
    }
}
