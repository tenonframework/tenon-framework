package org.tenonframework.server;

/**
 * Optional, container-specific extension discovered through {@link java.util.ServiceLoader}.
 *
 * <p>Providers invoke extensions around their native container lifecycle, so optional features
 * such as WebSocket can live in separate modules and be loaded only when explicitly added to the
 * application classpath. The provider itself has no compile-time dependency on the extension.</p>
 *
 * <p>Implementations are registered under
 * {@code META-INF/services/org.tenonframework.server.ServerExtension} and declare the
 * {@link #providerName()} they apply to, for example {@code undertow} or {@code tomcat}.</p>
 *
 * @param <T> the container-specific lifecycle handle supplied by the provider
 * @author Tang
 */
public interface ServerExtension<T> {

    /**
     * Returns the provider name this extension targets.
     * @return the provider name, never {@code null}
     */
    String providerName();

    /**
     * Called before the native container is started. Extensions may allocate resources,
     * attach handlers or register servlet container initializers through the handle.
     * @param handle the container-specific lifecycle handle
     * @param options the resolved server options
     */
    default void beforeStart(T handle, ServerOptions options) {
    }

    /**
     * Called after the native container has started.
     * @param handle the container-specific lifecycle handle
     * @param options the resolved server options
     */
    default void afterStart(T handle, ServerOptions options) {
    }

    /**
     * Called before the native container is stopped.
     * @param handle the container-specific lifecycle handle
     * @param options the resolved server options
     */
    default void beforeStop(T handle, ServerOptions options) {
    }

    /**
     * Called after the native container has stopped, for releasing extension resources.
     * @param handle the container-specific lifecycle handle
     * @param options the resolved server options
     */
    default void afterStop(T handle, ServerOptions options) {
    }
}
