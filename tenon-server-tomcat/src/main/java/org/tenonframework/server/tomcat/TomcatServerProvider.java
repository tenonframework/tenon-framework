package org.tenonframework.server.tomcat;

import org.tenonframework.server.Server;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.ServerProvider;

/**
 * ServiceLoader provider for the embedded Tomcat server implementation.
 *
 * @author Tang
 */
public final class TomcatServerProvider implements ServerProvider {

    @Override
    public String name() {
        return "tomcat";
    }

    @Override
    public Server create(ServerOptions options) {
        return new TomcatServer(options);
    }
}
