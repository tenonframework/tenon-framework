package org.tenonframework.server;

import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.server.config.ServerConfig;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.ProxyTrustConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.config.WebConfig;
import org.tenonframework.web.route.DynamicRouteRegistry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Container-neutral options passed to a {@link ServerProvider} when creating a {@link Server}.
 *
 * @author Tang
 */
public final class ServerOptions {

    private final int port;
    private final ConfigurableAppContext appContext;
    private final MultipartConfig multipartConfig;
    private final SerializationConfig serializationConfig;
    private final ProxyTrustConfig proxyTrustConfig;
    private final ServerConfig serverConfig;
    private final String serverName;
    private final List<Class<?>> websocketEndpoints;
    private final DynamicRouteRegistry dynamicRouteRegistry;
    private final List<Runnable> shutdownCallbacks;

    private ServerOptions(Builder builder) {
        this.port = builder.port;
        this.appContext = builder.appContext;
        this.multipartConfig = builder.multipartConfig == null
                ? new MultipartConfig() : builder.multipartConfig;
        this.serializationConfig = builder.serializationConfig == null
                ? new SerializationConfig() : builder.serializationConfig;
        this.proxyTrustConfig = builder.proxyTrustConfig == null
                ? ProxyTrustConfig.disabled() : builder.proxyTrustConfig;
        this.serverConfig = builder.serverConfig == null
                ? new ServerConfig() : builder.serverConfig;
        this.serverName = builder.serverName;
        this.websocketEndpoints = builder.websocketEndpoints.isEmpty()
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(builder.websocketEndpoints));
        this.dynamicRouteRegistry = builder.dynamicRouteRegistry;
        this.shutdownCallbacks = builder.shutdownCallbacks.isEmpty()
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(builder.shutdownCallbacks));
    }

    /** @return a new builder with default port and configuration */
    public static Builder builder() {
        return new Builder();
    }

    /** @return the configured HTTP port */
    public int port() {
        return port;
    }

    /** @return the application context, may be {@code null} for embedded use */
    public ConfigurableAppContext appContext() {
        return appContext;
    }

    /** @return the multipart configuration */
    public MultipartConfig multipartConfig() {
        return multipartConfig;
    }

    /** @return the JSON serialization configuration */
    public SerializationConfig serializationConfig() {
        return serializationConfig;
    }

    /** @return the trusted proxy configuration used for client IP resolution */
    public ProxyTrustConfig proxyTrustConfig() {
        return proxyTrustConfig;
    }

    /** @return the container-specific server configuration */
    public ServerConfig serverConfig() {
        return serverConfig;
    }

    /** @return the optional explicit provider name for programmatic selection, or {@code null} */
    public String serverName() {
        return serverName;
    }

    /** @return the discovered JSR-356 {@code @ServerEndpoint} classes, never {@code null} */
    public List<Class<?>> websocketEndpoints() {
        return websocketEndpoints;
    }

    /** @return the optional shared dynamic route registry, or {@code null} */
    public DynamicRouteRegistry dynamicRouteRegistry() {
        return dynamicRouteRegistry;
    }

    /** @return callbacks invoked after the container stops and before the context closes */
    public List<Runnable> shutdownCallbacks() {
        return shutdownCallbacks;
    }

    /** Fluent builder for {@link ServerOptions}. */
    public static final class Builder {

        private int port = 8080;
        private ConfigurableAppContext appContext;
        private MultipartConfig multipartConfig;
        private SerializationConfig serializationConfig;
        private ProxyTrustConfig proxyTrustConfig;
        private ServerConfig serverConfig;
        private String serverName;
        private List<Class<?>> websocketEndpoints = new ArrayList<>();
        private DynamicRouteRegistry dynamicRouteRegistry;
        private List<Runnable> shutdownCallbacks = new ArrayList<>();

        private Builder() {
        }

        /** @param port the HTTP port; @return this builder */
        public Builder port(int port) {
            this.port = port;
            return this;
        }

        /** @param appContext the application context; @return this builder */
        public Builder appContext(ConfigurableAppContext appContext) {
            this.appContext = appContext;
            return this;
        }

        /** @param webConfig the resolved web configuration; @return this builder */
        public Builder webConfig(WebConfig webConfig) {
            if (webConfig != null) {
                this.multipartConfig = webConfig.getMultipart();
                this.serializationConfig = webConfig.getSerialization();
                this.proxyTrustConfig = webConfig.getProxyTrust();
            }
            return this;
        }

        /** @param multipartConfig the multipart configuration; @return this builder */
        public Builder multipartConfig(MultipartConfig multipartConfig) {
            this.multipartConfig = multipartConfig;
            return this;
        }

        /** @param serializationConfig the JSON configuration; @return this builder */
        public Builder serializationConfig(SerializationConfig serializationConfig) {
            this.serializationConfig = serializationConfig;
            return this;
        }

        /** @param proxyTrustConfig the trusted proxy configuration; @return this builder */
        public Builder proxyTrustConfig(ProxyTrustConfig proxyTrustConfig) {
            this.proxyTrustConfig = proxyTrustConfig;
            return this;
        }

        /** @param serverConfig the container-specific server configuration; @return this builder */
        public Builder serverConfig(ServerConfig serverConfig) {
            this.serverConfig = serverConfig;
            return this;
        }

        /** @param serverName optional explicit provider name for programmatic selection; @return this builder */
        public Builder serverName(String serverName) {
            this.serverName = serverName;
            return this;
        }

        /**
         * Sets the JSR-356 endpoint classes to register with the container.
         * @param endpoints the annotated endpoint classes
         * @return this builder
         */
        public Builder websocketEndpoints(Collection<Class<?>> endpoints) {
            this.websocketEndpoints = endpoints == null
                    ? new ArrayList<>() : new ArrayList<>(endpoints);
            return this;
        }

        /**
         * Sets a shared registry that receives runtime-contributed routes so other components
         * such as OpenAPI generation can observe them.
         * @param dynamicRouteRegistry the registry
         * @return this builder
         */
        public Builder dynamicRouteRegistry(DynamicRouteRegistry dynamicRouteRegistry) {
            this.dynamicRouteRegistry = dynamicRouteRegistry;
            return this;
        }

        /**
         * Adds a callback invoked after the container stops and before the application context
         * closes, for example to unload runtime plugins while host beans are still available.
         * @param callback the callback
         * @return this builder
         */
        public Builder onShutdown(Runnable callback) {
            if (callback != null) {
                this.shutdownCallbacks.add(callback);
            }
            return this;
        }

        /** @return the immutable options */
        public ServerOptions build() {
            return new ServerOptions(this);
        }
    }
}
