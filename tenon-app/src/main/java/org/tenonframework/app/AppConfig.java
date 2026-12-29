package org.tenonframework.app;

import org.tenonframework.server.config.ServerConfig;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.WebConfig;

/**
 * Application configuration resolved from {@code config.yml}.
 *
 * @author Tang
 */
public final class AppConfig {

    private String name = "tenon-app";
    private int port = 8080;
    private String env = "dev";
    private final ServerConfig serverConfig = new ServerConfig();
    private final WebConfig web = new WebConfig();
    private final PluginConfig plugin = new PluginConfig();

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
     * Returns the container-specific server configuration from {@code server.undertow} and
     * {@code server.tomcat}.
     * @return the server configuration, never {@code null}
     */
    public ServerConfig getServerConfig() {
        return serverConfig;
    }

    /**
     * Returns the web-layer configuration.
     * @return the web configuration, never {@code null}
     */
    public WebConfig getWeb() {
        return web;
    }

    /**
     * Returns the plugin runtime configuration from the top-level {@code plugin} section.
     * @return the plugin configuration, never {@code null}
     */
    public PluginConfig getPlugin() {
        return plugin;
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
        return "AppConfig{name='" + name + "', port=" + port + ", env='" + env
                + "', serverConfig=" + serverConfig + ", web=" + web + ", plugin=" + plugin + "}";
    }
}
