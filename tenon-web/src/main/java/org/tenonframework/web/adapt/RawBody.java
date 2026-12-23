package org.tenonframework.web.adapt;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * An HTTP response body that must be written as raw bytes instead of being serialized as JSON.
 *
 * <p>Used by static resource serving, file downloads and any preformatted or binary content.
 * When a {@link org.tenonframework.web.Response} carries a {@code RawBody}, the framework writes
 * the bytes verbatim with the configured content type. If a {@code filename} is set, a
 * {@code Content-Disposition: attachment} header is added so the browser saves the file.</p>
 *
 * <p>The whole payload is held in memory; use {@link StreamBody} for large files.</p>
 *
 * @author Tang
 */
public final class RawBody {

    private final byte[] content;
    private final String contentType;
    private final String filename;

    /**
     * Creates a raw body with the given content type and no download file name.
     * @param content the response bytes
     * @param contentType the HTTP content type, for example {@code text/html; charset=UTF-8}
     */
    public RawBody(byte[] content, String contentType) {
        this(content, contentType, null);
    }

    /**
     * Creates a raw body, optionally marked as a download.
     * @param content the response bytes
     * @param contentType the HTTP content type
     * @param filename the download file name, or {@code null} to serve inline
     */
    public RawBody(byte[] content, String contentType, String filename) {
        this.content = content == null ? new byte[0] : content;
        this.contentType = contentType == null || contentType.trim().isEmpty()
                ? MimeTypes.OCTET_STREAM : contentType;
        this.filename = filename == null || filename.isEmpty() ? null : filename;
    }

    /**
     * Creates a download body, inferring the content type from the file name.
     * @param content the response bytes
     * @param filename the download file name, for example {@code report.pdf}
     * @return the raw body
     */
    public static RawBody download(byte[] content, String filename) {
        return new RawBody(content, MimeTypes.guess(filename), filename);
    }

    /**
     * Creates a download body with an explicit content type.
     * @param content the response bytes
     * @param contentType the HTTP content type
     * @param filename the download file name
     * @return the raw body
     */
    public static RawBody download(byte[] content, String contentType, String filename) {
        return new RawBody(content, contentType, filename);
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

    /**
     * Returns the download file name, or {@code null} when the body is served inline.
     * @return the file name
     */
    public String filename() {
        return filename;
    }
}
