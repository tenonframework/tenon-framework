package org.tenonframework.web.config;

/**
 * Web-layer configuration resolved from the {@code web} section of {@code config.yml}.
 *
 * @author Tang
 */
public final class WebConfig {

    private final MultipartConfig multipart = new MultipartConfig();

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
        return "WebConfig{multipart=" + multipart + "}";
    }
}
