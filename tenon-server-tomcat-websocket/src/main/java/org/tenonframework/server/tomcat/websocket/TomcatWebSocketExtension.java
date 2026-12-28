package org.tenonframework.server.tomcat.websocket;

import jakarta.websocket.DeploymentException;
import jakarta.websocket.server.ServerContainer;
import org.apache.tomcat.websocket.server.WsSci;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.ServerExtension;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.tomcat.TomcatExtensionHandle;
import org.tenonframework.server.websocket.WebSocketConfig;
import org.tenonframework.server.websocket.WebSocketEndpointRegistry;
import org.tenonframework.server.websocket.WebSocketSessionRegistry;

import java.util.Collections;
import java.util.List;

/**
 * Optional JSR-356 WebSocket extension for the embedded Tomcat provider.
 *
 * <p>Registers Tomcat's {@code WsSci} before startup and deploys Tenon-discovered
 * {@code @ServerEndpoint} classes once the {@link ServerContainer} is available.</p>
 *
 * @author Tang
 */
public final class TomcatWebSocketExtension implements ServerExtension<TomcatExtensionHandle> {

    private static final Log LOG = LogFactory.getLog(TomcatWebSocketExtension.class);

    private volatile WebSocketConfig config;
    private volatile List<Class<?>> endpoints = Collections.emptyList();

    @Override
    public String providerName() {
        return "tomcat";
    }

    @Override
    public void beforeStart(TomcatExtensionHandle handle, ServerOptions options) {
        WebSocketConfig resolved = WebSocketConfig.load();
        List<Class<?>> discovered = WebSocketEndpointRegistry.annotatedEndpoints(
                options.websocketEndpoints());
        if (!resolved.isEnabled() || discovered.isEmpty()) {
            return;
        }
        handle.addServletContainerInitializer(new WsSci());
        config = resolved;
        endpoints = discovered;
    }

    @Override
    public void afterStart(TomcatExtensionHandle handle, ServerOptions options) {
        List<Class<?>> registered = endpoints;
        if (registered.isEmpty()) {
            return;
        }
        Object attribute = handle.context().getServletContext()
                .getAttribute(WebSocketEndpointRegistry.SERVER_CONTAINER_ATTRIBUTE);
        if (!(attribute instanceof ServerContainer container)) {
            throw new IllegalStateException("Jakarta WebSocket ServerContainer is not available "
                    + "in the Tomcat ServletContext");
        }
        WebSocketConfig resolved = config;
        resolved.apply(container);
        try {
            WebSocketEndpointRegistry.register(container, registered);
        } catch (DeploymentException e) {
            throw new IllegalStateException("Failed to register Jakarta WebSocket endpoints", e);
        }
        LOG.info("WebSocket settings: " + resolved + ", endpoints=" + registered.size());
    }

    @Override
    public void beforeStop(TomcatExtensionHandle handle, ServerOptions options) {
        WebSocketSessionRegistry.global().closeAll(1001, "server shutdown");
    }
}
