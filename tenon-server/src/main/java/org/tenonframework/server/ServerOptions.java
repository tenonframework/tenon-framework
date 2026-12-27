package org.tenonframework.server;

import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.config.WebConfig;

/**
 * Container-neutral options passed to a {@link ServerProvider} when creating a {@link Server}.
 *
 * @author Tang
 */
public final class ServerOptions {

    private final int port;
    private final ConfigurableAppContext appContext;
    private final int workerThreads;
    private final MultipartConfig multipartConfig;
    private final SerializationConfig serializationConfig;
    private final String serverName;

    private ServerOptions(Builder builder) {
        this.port = builder.port;
        this.appContext = builder.appContext;
        this.workerThreads = Math.max(1, builder.workerThreads);
        this.multipartConfig = builder.multipartConfig == null
                ? new MultipartConfig() : builder.multipartConfig;
        this.serializationConfig = builder.serializationConfig == null
                ? new SerializationConfig() : builder.serializationConfig;
        this.serverName = builder.serverName;
    }

    /** @return a new builder with default thread and port settings */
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

    /** @return the maximum number of container worker threads */
    public int workerThreads() {
        return workerThreads;
    }

    /** @return the multipart configuration */
    public MultipartConfig multipartConfig() {
        return multipartConfig;
    }

    /** @return the JSON serialization configuration */
    public SerializationConfig serializationConfig() {
        return serializationConfig;
    }

    /** @return the optional explicit provider name, or {@code null} for automatic discovery */
    public String serverName() {
        return serverName;
    }

    /** Fluent builder for {@link ServerOptions}. */
    public static final class Builder {

        private int port = 8080;
        private ConfigurableAppContext appContext;
        private int workerThreads = Math.max(2, Runtime.getRuntime().availableProcessors() * 2);
        private MultipartConfig multipartConfig;
        private SerializationConfig serializationConfig;
        private String serverName;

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

        /** @param workerThreads the container worker thread count; @return this builder */
        public Builder workerThreads(int workerThreads) {
            this.workerThreads = workerThreads;
            return this;
        }

        /** @param webConfig the resolved web configuration; @return this builder */
        public Builder webConfig(WebConfig webConfig) {
            if (webConfig != null) {
                this.multipartConfig = webConfig.getMultipart();
                this.serializationConfig = webConfig.getSerialization();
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

        /** @param serverName optional explicit provider name; @return this builder */
        public Builder serverName(String serverName) {
            this.serverName = serverName;
            return this;
        }

        /** @return the immutable options */
        public ServerOptions build() {
            return new ServerOptions(this);
        }
    }
}
