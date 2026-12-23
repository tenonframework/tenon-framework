package com.example.web.download;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.adapt.ContentDisposition;
import org.tenonframework.web.adapt.MimeTypes;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.adapt.StreamBody;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit coverage for download body metadata, MIME inference and header encoding.
 *
 * @author Tang
 */
class DownloadBodyTest {

    @Test
    void guessesMimeTypes() {
        assertEquals("application/pdf", MimeTypes.guess("a.PDF"));
        assertEquals("text/plain; charset=UTF-8", MimeTypes.guess("dir/notes.txt"));
        assertEquals("application/zip", MimeTypes.guess("bundle.zip"));
        assertEquals("application/octet-stream", MimeTypes.guess("unknown.xyz"));
        assertEquals("application/octet-stream", MimeTypes.guess(null));
    }

    @Test
    void encodesNonAsciiFilenames() {
        String value = ContentDisposition.attachment("报告 2026.pdf");
        assertEquals("attachment; filename=\"__ 2026.pdf\"; "
                + "filename*=UTF-8''%E6%8A%A5%E5%91%8A%202026.pdf", value);
        assertEquals("attachment", ContentDisposition.attachment(null));
    }

    @Test
    void sanitizesInjectedFilenames() {
        String value = ContentDisposition.attachment("evil\r\nX-Injected: 1\".txt");
        assertFalse(value.contains("\r"));
        assertFalse(value.contains("\n"));
        assertTrue(value.contains("filename=\"evil__X-Injected: 1_.txt\""), value);
        assertTrue(value.contains("filename*=UTF-8''"), value);
    }

    @Test
    void rawBodyDownloadCarriesMetadata() {
        RawBody body = RawBody.download(DownloadFixtures.RAW, "report.pdf");
        assertEquals("application/pdf", body.contentType());
        assertEquals("report.pdf", body.filename());
        assertArrayEquals(DownloadFixtures.RAW, body.content());
        assertNull(new RawBody(DownloadFixtures.RAW, "text/plain").filename());
    }

    @Test
    void streamBodyExposesLengthAndFilename() throws Exception {
        StreamBody file = StreamBody.of(DownloadFixtures.FILE, "export.bin");
        assertEquals(DownloadFixtures.PAYLOAD.length, file.contentLength());
        assertEquals("export.bin", file.filename());
        assertEquals("application/octet-stream", file.contentType());
        try (InputStream in = file.open()) {
            assertArrayEquals(DownloadFixtures.PAYLOAD, in.readAllBytes());
        }
        assertNull(StreamBody.of(DownloadFixtures.FILE).filename());
    }

    @Test
    void unknownLengthStreamIsChunkedAndConsumedOnce() throws Exception {
        StreamBody body = StreamBody.of(new ByteArrayInputStream(DownloadFixtures.RAW),
                "application/octet-stream", "chunk.bin");
        assertEquals(StreamBody.UNKNOWN_LENGTH, body.contentLength());
        assertEquals("chunk.bin", body.filename());
        try (InputStream in = body.open()) {
            assertArrayEquals(DownloadFixtures.RAW, in.readAllBytes());
        }
        assertThrows(IllegalStateException.class, body::open);
    }
}
