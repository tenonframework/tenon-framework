package org.tenonframework.context;

/**
 * Lifecycle-aware application context used by the bootstrap and test infrastructure.
 *
 * <p>This interface separates the read-only {@link AppContext} contract exposed to application
 * code from the operations that change the context's lifecycle. {@link #refresh()} completes
 * initialization (listener registration, global holder publication and the refreshed event) and
 * must be called exactly once, by the bootstrap layer, before any request is served.</p>
 *
 * <p>{@link #close()} releases {@code @PreDestroy} callbacks and clears the global holder. It is
 * normally triggered by {@code TenonServer.stop()} (or the JVM shutdown hook) as the last step
 * of the graceful shutdown sequence. Calling it directly bypasses request draining and Netty
 * event loop shutdown, so application code should not invoke it.</p>
 *
 * @author Tang
 */
public interface ConfigurableAppContext extends AppContext, AutoCloseable {

    /**
     * Completes context initialization and publishes a refreshed event. Idempotent and
     * illegal after the context has been closed.
     */
    void refresh();

    /**
     * Releases resources held by this instance as the final step of graceful shutdown.
     */
    @Override
    void close();
}
