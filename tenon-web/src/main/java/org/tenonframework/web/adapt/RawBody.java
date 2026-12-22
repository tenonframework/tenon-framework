package org.tenonframework.web.adapt;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * An HTTP response body that must be written as raw bytes instead of being serialized as JSON.
 *
 * <p>Used by filters such as static resource serving that need to return binary or preformatted
 * content. When a {@link org.tenonframework.web.Response} carries a {@code RawBody}, the framework
 * writes the bytes verbatim with the configured content type.</p>
 *
 * @author Tang
 */
public final class RawBody {

    private final byte[] content;
    private final String contentType;

    /**
     * Creates a raw body with the given content type.
     * @param content the response bytes
     * @param contentType the HTTP content type, for example {@code text/html; charset=UTF-8}
     */
    public RawBody(byte[] content, String contentType) {
        this.content = content == null ? new byte[0] : content;
        this.contentType = contentType == null || contentType.trim().isEmpty()
                ? "application/octet-stream" : contentType;
    }

    /**
     * Creates a raw body from text using UTF-8.
     * @param text the text
     * @param contentType the HTTP content type
     * @return the raw body
     */
    public static RawBody utf8(String text, String contentType) {
        return text(text, contentType, StandardCharsets.UTF_8);
    }

    /**
     * Creates a raw body from text using the given charset.
     * @param text the text
     * @param contentType the HTTP content type
     * @param charset the charset
     * @return the raw body
     */
    public static RawBody text(String text, String contentType, Charset charset) {
        Charset effective = charset == null ? StandardCharsets.UTF_8 : charset;
        return new RawBody(text == null ? new byte[0] : text.getBytes(effective), contentType);
    }

    /**
     * Returns the response bytes.
     * @return the content
     */
    public byte[] content() {
        return content;
    }

    /**
     * Returns the HTTP content type.
     * @return the content type
     */
    public String contentType() {
        return contentType;
    }
}
