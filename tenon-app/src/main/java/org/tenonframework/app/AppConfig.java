package org.tenonframework.app;

import org.tenonframework.web.config.MultipartConfig;

/**
 * Application configuration resolved from {@code config.yml}.
 *
 * @author Tang
 */
public final class AppConfig {

    private String name = "tenon-app";
    private int port = 8080;
    private String env = "dev";
    private final MultipartConfig multipart = new MultipartConfig();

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
     * Returns the multipart upload configuration.
     * @return the multipart configuration, never {@code null}
     */
    public MultipartConfig getMultipart() {
        return multipart;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "AppConfig{name='" + name + "', port=" + port + ", env='" + env
                + "', multipart=" + multipart + "}";
    }
}
