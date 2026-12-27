package org.tenonframework.app;

import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.WebConfig;

/**
 * Application configuration resolved from {@code config.yml}.
 *
 * @author Tang
 */
public final class AppConfig {

    private String name = "tenon-app";
    private String server;
    private int port = 8080;
    private String env = "dev";
    private int workerThreads = Math.max(2, Runtime.getRuntime().availableProcessors() * 2);
    private final WebConfig web = new WebConfig();

    /**
     * Returns the application name.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the application name.
     * @param name the name
     */
    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
    }

    /**
     * Returns the explicitly selected server provider name, or {@code null} for automatic
     * single-provider discovery.
     * @return the provider name, or {@code null}
     */
    public String getServer() {
        return server;
    }

    /**
     * Selects the HTTP server provider, for example {@code undertow} or {@code tomcat}.
     * @param server the provider name
     */
    public void setServer(String server) {
        this.server = server == null || server.trim().isEmpty() ? null : server.trim();
    }

    /**
     * Returns the HTTP server port.
     * @return the port
     */
    public int getPort() {
        return port;
    }

    /**
     * Sets the HTTP server port.
     * @param port the port
     */
    public void setPort(int port) {
        if (port > 0 && port <= 65535) {
            this.port = port;
        }
    }

    /**
     * Returns the active environment profile.
     * @return the env
     */
    public String getEnv() {
        return env;
    }

    /**
     * Sets the active environment profile.
     * @param env the env
     */
    public void setEnv(String env) {
        if (env != null && !env.trim().isEmpty()) {
            this.env = env.trim();
        }
    }

    /**
     * Returns the maximum number of container worker threads.
     * @return the worker thread count
     */
    public int getWorkerThreads() {
        return workerThreads;
    }

    /**
     * Sets the maximum number of container worker threads.
     * @param workerThreads the worker thread count
     */
    public void setWorkerThreads(int workerThreads) {
        if (workerThreads > 0) {
            this.workerThreads = workerThreads;
        }
    }

    /**
     * Returns the web-layer configuration.
     * @return the web configuration, never {@code null}
     */
    public WebConfig getWeb() {
        return web;
    }

    /**
     * Returns the multipart upload configuration.
     * @return the multipart configuration, never {@code null}
     * @deprecated Use {@link #getWeb()} and {@link WebConfig#getMultipart()} instead.
     */
    @Deprecated
    public MultipartConfig getMultipart() {
        return web.getMultipart();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "AppConfig{name='" + name + "', server=" + server + ", port=" + port + ", env='" + env
                + "', workerThreads=" + workerThreads + ", web=" + web + "}";
    }
}
