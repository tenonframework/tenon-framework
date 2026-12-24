package org.tenonframework.web.websocket;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the WebSocket pipeline customizer.
 *
 * <p>{@link WebSocketSessionRegistry} is bound as a singleton so endpoints can inject it for
 * broadcasting. {@link WebSocketConfiguration} and {@link WebSocketHandler} are deliberately
 * left unbound so that user-declared {@code @Bean} contributions and scanned
 * {@code @Component} endpoints can take effect without duplicate-binding errors.
 * {@link WebSocketPipelineCustomizer} resolves the configuration from the injector at
 * construction time.</p>
 *
 * @author Tang
 */
public final class WebSocketModule extends AbstractModule {

    /**
     * Creates a new WebSocketModule.
     */
    public WebSocketModule() {
    }

    /**
     * Configures the WebSocket bindings.
     */
    @Override
    protected void configure() {
        bind(WebSocketSessionRegistry.class).in(Scopes.SINGLETON);
        bind(WebSocketPipelineCustomizer.class).in(Scopes.SINGLETON);
    }
}
