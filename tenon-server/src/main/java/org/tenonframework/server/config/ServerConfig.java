package org.tenonframework.server.config;

/**
 * Container-specific server settings read from the {@code server} section of {@code config.yml}.
 *
 * <p>Only the settings for the active provider are applied; the other section is ignored.</p>
 *
 * @author Tang
 */
public final class ServerConfig {

    private final UndertowConfig undertow = new UndertowConfig();
    private final TomcatConfig tomcat = new TomcatConfig();

    /**
     * Returns the Undertow-specific settings from {@code server.undertow}.
     * @return the Undertow configuration, never {@code null}
     */
    public UndertowConfig getUndertow() {
        return undertow;
    }

    /**
     * Returns the Tomcat-specific settings from {@code server.tomcat}.
     * @return the Tomcat configuration, never {@code null}
     */
    public TomcatConfig getTomcat() {
        return tomcat;
    }

    @Override
    public String toString() {
        return "ServerConfig{undertow=" + undertow + ", tomcat=" + tomcat + "}";
    }
}
