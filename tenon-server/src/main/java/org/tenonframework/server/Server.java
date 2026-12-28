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
}
