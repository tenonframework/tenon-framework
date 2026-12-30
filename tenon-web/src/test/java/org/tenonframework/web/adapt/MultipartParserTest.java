package org.tenonframework.web.adapt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.multipart.MultipartException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for multipart temporary file cleanup and file name sanitization.
 *
 * @author Tang
 */
class MultipartParserTest {

    @TempDir
    Path tempDir;

    @Test
    void sanitizesControlCharactersAndPathSegmentsInFileName() throws IOException {
        MultipartConfig config = config();
        byte[] body = body("b1", "../../evil\u0001name.txt", "hello");
        MultipartData data = MultipartParser.parse(body, "multipart/form-data; boundary=b1", config);
        try {
            List<UploadedFile> files = data.getFiles();
            assertEquals(1, files.size());
            assertEquals("file", files.get(0).name());
            String name = files.get(0).originalName();
            assertFalse(name.contains("/"));
            assertFalse(name.contains("\\"));
            assertFalse(name.contains("\u0001"));
            assertEquals("evil_name.txt", name);
        } finally {
            data.cleanup();
        }
    }

    @Test
    void cleansTemporaryFilesWhenParsingFailsWithNonMultipartException() throws IOException {
        MultipartConfig config = config();
        config.setMaxFileSize(4L);
        byte[] body = body("b2", "ok.txt", "hello", "too-big.txt", "0123456789");

        assertThrows(MultipartException.class,
                () -> MultipartParser.parse(body, "multipart/form-data; boundary=b2", config));
        try (var entries = Files.list(tempDir)) {
            assertFalse(entries.findAny().isPresent(),
                    "temporary files from earlier parts must be deleted on failure");
        }
    }

    private MultipartConfig config() {
        MultipartConfig config = new MultipartConfig();
        config.setLocation(tempDir.toString());
        config.setFileSizeThreshold(0L);
        return config;
    }

    private static byte[] body(String boundary, String filename, String content) {
        return body(boundary, filename, content, null, null);
    }

    private static byte[] body(String boundary, String firstFile, String firstContent,
                               String secondFile, String secondContent) {
        StringBuilder builder = new StringBuilder();
        builder.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"file\"; filename=\"")
                .append(firstFile).append("\"\r\n")
                .append("Content-Type: text/plain\r\n\r\n")
                .append(firstContent).append("\r\n");
        if (secondFile != null) {
            builder.append("--").append(boundary).append("\r\n")
                    .append("Content-Disposition: form-data; name=\"file2\"; filename=\"")
                    .append(secondFile).append("\"\r\n")
                    .append("Content-Type: text/plain\r\n\r\n")
                    .append(secondContent).append("\r\n");
        }
        builder.append("--").append(boundary).append("--\r\n");
        return builder.toString().getBytes(StandardCharsets.UTF_8);
    }
}
