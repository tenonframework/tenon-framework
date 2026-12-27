package org.tenonframework.server.undertow;

import org.tenonframework.server.Server;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.ServerProvider;

/**
 * ServiceLoader provider for the Undertow server implementation.
 *
 * @author Tang
 */
public final class UndertowServerProvider implements ServerProvider {

    @Override
    public String name() {
        return "undertow";
    }

    @Override
    public Server create(ServerOptions options) {
        return new UndertowServer(options);
    }
}
