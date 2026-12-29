package org.tenonframework.server;

/**
 * Contract of an embedded Tenon HTTP server, independent of the underlying container.
 *
 * <p>Applications obtain an instance through {@link ServerFactory}. Adding a single provider
 * dependency ({@code tenon-server-undertow} or {@code tenon-server-tomcat}) selects that
 * container automatically; when multiple providers are present, {@code undertow} is the
 * default.</p>
 *
 * @author Tang
 */
public interface Server {

    /** Starts the server and blocks until it is stopped. */
    void start() throws InterruptedException;

    /** Starts the server without blocking the caller. */
    void startAsync();

    /** Stops the server, drains in-flight requests and closes the application context. */
    void stop();

    /**
     * Returns the port the server is actually bound to, useful when port {@code 0} is requested.
     * @return the bound port, or the configured port when not running
     */
    int boundPort();

    /** @return the provider name, for example {@code undertow} or {@code tomcat} */
    String name();

    /**
     * Registers controllers owned by the given owner (for example a plugin id) and exposes
     * their JAX-RS annotated methods as routes. May be called before or after startup; calling
     * again with the same owner replaces that owner's routes.
     *
     * @param owner the route owner, must not be blank
     * @param controllers the controller instances to scan
     * @throws IllegalStateException when a route conflicts with a static or another owner's route
     */
    default void registerRoutes(String owner, Object... controllers) {
        throw new UnsupportedOperationException("Dynamic routes are not supported by " + name());
    }

    /**
     * Removes all routes registered for the given owner. Unknown owners are ignored.
     *
     * @param owner the route owner
     */
    default void unregisterRoutes(String owner) {
    }
}
