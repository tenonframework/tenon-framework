package org.tenonframework.web.adapt;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A response body streamed from a file or an {@link InputStream} without buffering the whole
 * payload in memory.
 *
 * <p>Controller methods can return this type directly, or set it through
 * {@link org.tenonframework.web.Response#body(Object)}. The framework writes it through Netty's
 * {@code ChunkedWriteHandler}: when the content length is known a {@code Content-Length} header is
 * used, otherwise the response is transferred with chunked encoding. Setting a {@code filename}
 * adds a {@code Content-Disposition: attachment} header.</p>
 *
 * @author Tang
 */
public final class StreamBody {

    /** Value indicating that the content length is unknown and chunked encoding must be used. */
    public static final long UNKNOWN_LENGTH = -1L;

    private final Path path;
    private final InputStream stream;
    private final AtomicBoolean streamClaimed = new AtomicBoolean();
    private final String contentType;
    private final String filename;
    private final long contentLength;

    private StreamBody(Path path, InputStream stream, String contentType,
                       String filename, long contentLength) {
        this.path = path;
        this.stream = stream;
        this.contentType = contentType == null || contentType.trim().isEmpty()
                ? MimeTypes.OCTET_STREAM : contentType;
        this.filename = filename == null || filename.isEmpty() ? null : filename;
        this.contentLength = contentLength;
    }

    /**
     * Streams a file inline, inferring the content type from its name.
     * @param path the file path
     * @return the stream body
     */
    public static StreamBody of(Path path) {
        return of(path, null);
    }

    /**
     * Streams a file, optionally as a download with the given file name.
     * @param path the file path
     * @param filename the download file name, or {@code null} to serve inline
     * @return the stream body
     */
    public static StreamBody of(Path path, String filename) {
        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }
        String name = filename != null ? filename
                : (path.getFileName() == null ? "download" : path.getFileName().toString());
        return new StreamBody(path, null, MimeTypes.guess(name), filename, sizeOf(path));
    }

    /**
     * Streams a file with an explicit content type and download file name.
     * @param path the file path
     * @param contentType the HTTP content type
     * @param filename the download file name, or {@code null} to serve inline
     * @return the stream body
     */
    public static StreamBody of(Path path, String contentType, String filename) {
        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }
        return new StreamBody(path, null, contentType == null ? MimeTypes.guess(filename) : contentType,
                filename, sizeOf(path));
    }

    /**
     * Streams an arbitrary input stream inline with an explicit content type. The length is
     * unknown, so the response uses chunked encoding.
     * @param stream the input stream, consumed once and closed by the framework
     * @param contentType the HTTP content type
     * @return the stream body
     */
    public static StreamBody of(InputStream stream, String contentType) {
        return of(stream, contentType, null);
    }

    /**
     * Streams an arbitrary input stream as a download. The length is unknown, so the response
     * uses chunked encoding.
     * @param stream the input stream, consumed once and closed by the framework
     * @param contentType the HTTP content type
     * @param filename the download file name
     * @return the stream body
     */
    public static StreamBody of(InputStream stream, String contentType, String filename) {
        if (stream == null) {
            throw new IllegalArgumentException("stream must not be null");
        }
        return new StreamBody(null, stream,
                contentType == null ? MimeTypes.guess(filename) : contentType,
                filename, UNKNOWN_LENGTH);
    }

    private static long sizeOf(Path path) {
        try {
            return Files.size(path);
        } catch (IOException | RuntimeException e) {
            return UNKNOWN_LENGTH;
        }
    }

    /**
     * Opens the underlying stream. Called once by the framework when writing the response.
     * @return the input stream
     * @throws IOException when the file cannot be opened
     * @throws IllegalStateException when this body has already been consumed
     */
    public InputStream open() throws IOException {
        if (path != null) {
            return Files.newInputStream(path);
        }
        if (!streamClaimed.compareAndSet(false, true)) {
            throw new IllegalStateException("StreamBody has already been consumed");
        }
        return stream;
    }

    /**
     * Returns the HTTP content type.
     * @return the content type
     */
    public String contentType() {
        return contentType;
    }

    /**
     * Returns the download file name, or {@code null} when served inline.
     * @return the file name
     */
    public String filename() {
        return filename;
    }

    /**
     * Returns the content length, or {@link #UNKNOWN_LENGTH} when chunked encoding is required.
     * @return the length in bytes
     */
    public long contentLength() {
        return contentLength;
    }
}
