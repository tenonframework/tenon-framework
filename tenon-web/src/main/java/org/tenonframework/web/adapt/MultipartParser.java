package org.tenonframework.web.adapt;

import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.context.DefaultUploadedFile;
import org.tenonframework.web.multipart.MultipartException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.UUID;

/**
 * Container-neutral {@code multipart/form-data} parser operating on buffered request bytes.
 *
 * <p>Files at or above the configured threshold are spooled to the configured temporary
 * directory. All temporary files are removed through {@link MultipartData#cleanup()}, so the
 * parser does not rely on {@code deleteOnExit}.</p>
 *
 * @author Tang
 */
public final class MultipartParser {

    private static final byte[] CRLF = {'\r', '\n'};
    private static final byte[] HEADER_END = {'\r', '\n', '\r', '\n'};
    private static final int MAX_FILE_NAME_LENGTH = 128;

    private MultipartParser() {
    }

    /**
     * Parses the request body using the default multipart configuration.
     * @param body the raw request body
     * @param contentType the Content-Type header value
     * @return the multipart data
     */
    public static MultipartData parse(byte[] body, String contentType) {
        return parse(body, contentType, new MultipartConfig());
    }

    /**
     * Parses the request body.
     * @param body the raw request body
     * @param contentType the Content-Type header value
     * @param config the multipart upload configuration
     * @return the multipart data
     * @throws MultipartException when uploads are disabled or a size limit is exceeded
     */
    public static MultipartData parse(byte[] body, String contentType, MultipartConfig config) {
        MultipartConfig effective = config == null ? new MultipartConfig() : config;
        MultipartData data = new MultipartData(true);
        if (!effective.isEnabled()) {
            throw new MultipartException(400, "Multipart uploads are disabled");
        }
        byte[] bytes = body == null ? new byte[0] : body;
        String boundary = extractBoundary(contentType);
        if (boundary == null) {
            data.cleanup();
            throw new MultipartException(400, "Missing multipart boundary");
        }
        byte[] delimiter = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        Path directory = Paths.get(effective.getLocation());
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create multipart temp directory: " + directory, e);
        }
        try {
            int pos = find(bytes, delimiter, 0);
            if (pos < 0) {
                throw new MultipartException(400, "Malformed multipart body");
            }
            pos += delimiter.length;
            long totalFileSize = 0L;
            while (pos + 1 < bytes.length) {
                if (bytes[pos] == '-' && bytes[pos + 1] == '-') {
                    return data; // Closing --boundary--
                }
                if (bytes[pos] == '\r' && bytes[pos + 1] == '\n') {
                    pos += 2;
                }
                int partEnd = find(bytes, delimiter, pos);
                if (partEnd < 0) {
                    throw new MultipartException(400, "Malformed multipart body");
                }
                int headerEnd = find(bytes, HEADER_END, pos);
                if (headerEnd < 0 || headerEnd > partEnd) {
                    throw new MultipartException(400, "Malformed multipart part headers");
                }
                String headers = new String(bytes, pos, headerEnd - pos, StandardCharsets.UTF_8);
                int contentStart = headerEnd + HEADER_END.length;
                int contentEnd = partEnd;
                if (contentEnd >= CRLF.length
                        && bytes[contentEnd - CRLF.length] == '\r'
                        && bytes[contentEnd - 1] == '\n') {
                    contentEnd -= CRLF.length;
                }
                int length = contentEnd - contentStart;
                byte[] content = Arrays.copyOfRange(bytes, contentStart, contentEnd);
                String disposition = headerValue(headers, "Content-Disposition");
                String fieldName = parameter(disposition, "name");
                String filename = parameter(disposition, "filename");
                if (filename != null) {
                    String originalName = safeFileName(filename);
                    String partType = headerValue(headers, "Content-Type");
                    if (effective.getMaxFileSize() > 0 && length > effective.getMaxFileSize()) {
                        throw new MultipartException(413, "File '" + originalName
                                + "' exceeds max-file-size " + effective.getMaxFileSize());
                    }
                    totalFileSize += length;
                    if (totalFileSize > effective.getMaxRequestSize()) {
                        throw new MultipartException(413,
                                "Uploaded files exceed max-request-size " + effective.getMaxRequestSize());
                    }
                    UploadedFile file;
                    if (length < effective.getFileSizeThreshold()) {
                        file = new DefaultUploadedFile(fieldName, originalName, partType, content);
                    } else {
                        try {
                            Path target = directory.resolve(UUID.randomUUID() + "_" + originalName);
                            Files.write(target, content, StandardOpenOption.CREATE_NEW);
                            file = new DefaultUploadedFile(fieldName, originalName, partType,
                                    target.toFile());
                        } catch (IOException e) {
                            throw new IllegalStateException("Cannot spool multipart file", e);
                        }
                    }
                    data.addFile(file);
                } else if (fieldName != null) {
                    data.addField(fieldName, new String(content, StandardCharsets.UTF_8));
                }
                pos = partEnd + delimiter.length;
            }
            return data;
        } catch (RuntimeException | Error e) {
            data.cleanup();
            throw e;
        }
    }

    /**
     * Extracts the boundary token from a {@code multipart/form-data} Content-Type.
     * @param contentType the header value
     * @return the boundary, or {@code null} when absent
     */
    private static String extractBoundary(String contentType) {
        if (contentType == null) {
            return null;
        }
        for (String part : contentType.split(";")) {
            String trimmed = part.trim();
            if (trimmed.regionMatches(true, 0, "boundary=", 0, 9)) {
                String value = trimmed.substring(9).trim();
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                return value.isEmpty() ? null : value;
            }
        }
        return null;
    }

    /**
     * Returns a case-insensitive header value from a part's raw header block.
     * @param headers the raw header block
     * @param name the header name
     * @return the value, or {@code null} when absent
     */
    private static String headerValue(String headers, String name) {
        for (String line : headers.split("\\r?\\n")) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase(name)) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }

    /**
     * Returns a quoted or unquoted parameter from a header value such as Content-Disposition.
     * @param header the header value
     * @param name the parameter name
     * @return the parameter value, or {@code null} when absent
     */
    private static String parameter(String header, String name) {
        if (header == null) {
            return null;
        }
        String marker = name + "=";
        int index = header.indexOf(marker);
        if (index < 0) {
            return null;
        }
        String value = header.substring(index + marker.length()).trim();
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon).trim();
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        return value;
    }

    /**
     * Returns the original file name without any client-supplied path components.
     * @param name the raw file name
     * @return the sanitized file name
     */
    private static String safeFileName(String name) {
        if (name == null || name.isEmpty()) {
            return "upload.bin";
        }
        String normalized = name.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String base = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        StringBuilder clean = new StringBuilder(base.length());
        for (int i = 0; i < base.length() && clean.length() < MAX_FILE_NAME_LENGTH; i++) {
            char c = base.charAt(i);
            if (c < 0x20 || c == 0x7F || c == '/' || c == '\\' || c == ':' || c == '"'
                    || c == '<' || c == '>' || c == '|' || c == '?' || c == '*') {
                clean.append('_');
            } else {
                clean.append(c);
            }
        }
        String result = clean.toString().trim();
        if (result.isEmpty() || ".".equals(result) || "..".equals(result)) {
            return "upload.bin";
        }
        return result;
    }

    /**
     * Finds a byte pattern within a range.
     * @param bytes the source bytes
     * @param pattern the pattern
     * @param from the first index to inspect
     * @return the index of the pattern, or {@code -1} when absent
     */
    private static int find(byte[] bytes, byte[] pattern, int from) {
        outer:
        for (int i = from; i <= bytes.length - pattern.length; i++) {
            for (int j = 0; j < pattern.length; j++) {
                if (bytes[i + j] != pattern[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
