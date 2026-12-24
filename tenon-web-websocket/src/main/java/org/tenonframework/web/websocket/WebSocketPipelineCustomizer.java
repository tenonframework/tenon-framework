package org.tenonframework.web.websocket;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateHandler;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.pipeline.ChannelPipelineCustomizer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Installs the WebSocket protocol and frame handlers into every accepted channel.
 *
 * <p>The configuration is resolved eagerly: an explicit {@code @Bean} contribution takes
 * precedence, otherwise the {@code web.websocket} section of {@code config.yml} is used.
 * The shared {@link WebSocketSessionRegistry} is injected, and all beans assignable to
 * {@link WebSocketHandler} become endpoints.</p>
 *
 * @author Tang
 */
public final class WebSocketPipelineCustomizer implements ChannelPipelineCustomizer {

    private static final Log LOG = LogFactory.getLog(WebSocketPipelineCustomizer.class);

    private final WebSocketConfiguration configuration;
    private final WebSocketSessionRegistry registry;
    private final List<WebSocketHandler> handlers;

    /**
     * Creates the customizer, resolving configuration and endpoints from the container.
     * @param injector the injector
     * @param registry the shared session registry
     */
    @Inject
    public WebSocketPipelineCustomizer(Injector injector, WebSocketSessionRegistry registry) {
        Binding<WebSocketConfiguration> configBinding =
                injector.getExistingBinding(Key.get(WebSocketConfiguration.class));
        this.configuration = configBinding != null
                ? configBinding.getProvider().get() : WebSocketConfigLoader.load();
        this.registry = registry == null ? new WebSocketSessionRegistry() : registry;
        this.handlers = discoverHandlers(injector);
        LOG.info("WebSocket " + (configuration.isEnabled() ? "enabled" : "disabled")
                + " with " + handlers.size() + " endpoint(s): " + configuration);
    }

    /**
     * Creates the customizer with explicit collaborators. Useful for tests and direct use.
     * @param configuration the configuration
     * @param registry the session registry
     * @param handlers the endpoints
     */
    public WebSocketPipelineCustomizer(WebSocketConfiguration configuration,
                                       WebSocketSessionRegistry registry,
                                       List<WebSocketHandler> handlers) {
        this.configuration = configuration == null ? new WebSocketConfiguration() : configuration;
        this.registry = registry == null ? new WebSocketSessionRegistry() : registry;
        this.handlers = handlers == null
                ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(handlers));
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public WebSocketConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Returns the shared session registry.
     * @return the registry
     */
    public WebSocketSessionRegistry getRegistry() {
        return registry;
    }

    /**
     * Returns the discovered endpoints.
     * @return an unmodifiable list of endpoints
     */
    public List<WebSocketHandler> getHandlers() {
        return handlers;
    }

    /**
     * Adds the WebSocket handlers before the MVC HTTP handler.
     * @param pipeline the channel pipeline
     * @param businessPool executor for endpoint callbacks
     */
    @Override
    public void customize(ChannelPipeline pipeline, ExecutorService businessPool) {
        if (!configuration.isEnabled()) {
            return;
        }
        if (configuration.getIdleTimeoutSeconds() > 0) {
            pipeline.addLast(new IdleStateHandler(configuration.getIdleTimeoutSeconds(), 0, 0));
        }
        pipeline.addLast(new WebSocketServerProtocolHandler(configuration.toProtocolConfig()));
        pipeline.addLast(new WebSocketFrameHandler(configuration, registry, handlers, businessPool));
    }

    /**
     * Returns the invocation order of this customizer.
     * @return the order
     */
    @Override
    public int order() {
        return 10;
    }

    private static List<WebSocketHandler> discoverHandlers(Injector injector) {
        List<WebSocketHandler> result = new ArrayList<>();
        for (Binding<?> binding : injector.getAllBindings().values()) {
            Key<?> key = binding.getKey();
            if (key.getAnnotation() instanceof com.google.inject.name.Named) {
                continue; // Skip alias bindings to avoid duplicates.
            }
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (WebSocketHandler.class.isAssignableFrom(raw)
                    && WebSocketPipelineCustomizer.class != raw) {
                Object bean = injector.getInstance(key);
                if (bean instanceof WebSocketHandler) {
                    result.add((WebSocketHandler) bean);
                }
            }
        }
        return Collections.unmodifiableList(result);
    }
}
