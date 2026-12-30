package org.tenonframework.web.config;

/**
 * Web-layer configuration resolved from the {@code web} section of {@code config.yml}.
 *
 * @author Tang
 */
public final class WebConfig {

    private final MultipartConfig multipart = new MultipartConfig();
    private final SerializationConfig serialization = new SerializationConfig();
    private ProxyTrustConfig proxyTrust = ProxyTrustConfig.disabled();

    /**
     * Returns the multipart upload configuration.
     * @return the multipart configuration, never {@code null}
     */
    public MultipartConfig getMultipart() {
        return multipart;
    }

    /**
     * Returns the JSON serialization configuration.
     * @return the serialization configuration, never {@code null}
     */
    public SerializationConfig getSerialization() {
        return serialization;
    }

    /**
     * Returns the trusted proxy configuration for client IP resolution.
     * @return the proxy trust configuration, never {@code null}
     */
    public ProxyTrustConfig getProxyTrust() {
        return proxyTrust;
    }

    /**
     * Sets the trusted proxy configuration for client IP resolution.
     * @param proxyTrust the proxy trust configuration
     */
    public void setProxyTrust(ProxyTrustConfig proxyTrust) {
        this.proxyTrust = proxyTrust == null ? ProxyTrustConfig.disabled() : proxyTrust;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "WebConfig{multipart=" + multipart + ", serialization=" + serialization
                + ", proxyTrust=" + proxyTrust + "}";
    }
}
