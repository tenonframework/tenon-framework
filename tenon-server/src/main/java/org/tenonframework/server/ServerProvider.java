package org.tenonframework.server;

/**
 * ServiceLoader SPI implemented by each HTTP container module.
 *
 * <p>Providers are discovered from {@code META-INF/services/org.tenonframework.server.ServerProvider}
 * on the application classpath. Declaring a single provider jar on the classpath is enough to
 * switch the server implementation, with no application code changes.</p>
 *
 * @author Tang
 */
public interface ServerProvider {

    /** @return the short identifier used by {@code app.server}, for example {@code undertow} */
    String name();

    /**
     * Creates a server for the given options.
     * @param options the resolved server options
     * @return a new server instance
     */
    Server create(ServerOptions options);
}
