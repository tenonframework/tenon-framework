package org.tenonframework.web.websocket;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates WebSocket support when this module is on the classpath.
 *
 * @author Tang
 */
public final class WebSocketModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the WebSocket module
     */
    @Override
    public Module getModule() {
        return new WebSocketModule();
    }

    /**
     * Returns the provider order, after the other web extensions.
     * @return the order
     */
    @Override
    public int order() {
        return 55;
    }
}
