package org.tenonframework.web.config;

/**
 * Web-layer configuration resolved from the {@code web} section of {@code config.yml}.
 *
 * @author Tang
 */
public final class WebConfig {

    private final MultipartConfig multipart = new MultipartConfig();
    private final SerializationConfig serialization = new SerializationConfig();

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
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "WebConfig{multipart=" + multipart + ", serialization=" + serialization + "}";
    }
}
