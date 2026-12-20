package org.tenonframework.core.log;

/**
 * Minimal logging facade that decouples Tenon from a concrete logging backend.
 *
 * @author Tang
 */
public interface Log {

    /**
     * Logs a trace-level message.
     * @param msg the msg
     */
    void trace(String msg);

    /**
     * Logs a debug-level message.
     * @param msg the msg
     */
    void debug(String msg);

    /**
     * Logs an info-level message.
     * @param msg the msg
     */
    void info(String msg);

    /**
     * Logs a warn-level message.
     * @param msg the msg
     */
    void warn(String msg);

    /**
     * Logs a warn-level message.
     * @param msg the msg
     * @param t the t
     */
    void warn(String msg, Throwable t);

    /**
     * Logs an error-level message.
     * @param msg the msg
     */
    void error(String msg);

    /**
     * Logs an error-level message.
     * @param msg the msg
     * @param t the t
     */
    void error(String msg, Throwable t);

    /**
     * Returns whether debug logging is enabled.
     * @return the result
     */
    boolean isDebugEnabled();
}
