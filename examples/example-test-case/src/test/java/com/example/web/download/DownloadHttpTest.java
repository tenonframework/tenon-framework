package com.example.web.download;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that controller routes can serve raw bytes, streamed files and downloads through the
 * real Netty pipeline, including non-ASCII file names and HEAD semantics.
 *
 * @author Tang
 */
@TenonTest
class DownloadHttpTest {

    private static TenonHttpServer server;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(DownloadHttpTest.class, "com.example.web.download");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void rawBodyDownloadSendsBytesAndDisposition() throws Exception {
        HttpResponse<byte[]> response = get("/download/raw");
        assertEquals(200, response.statusCode());
        assertArrayEquals(DownloadFixtures.RAW, response.body());
        assertTrue(header(response, "Content-Type").startsWith("application/pdf"));
        String disposition = header(response, "Content-Disposition");
        assertTrue(disposition.startsWith("attachment; "), disposition);
        assertTrue(disposition.contains("filename=\"__ 2026.pdf\""), disposition);
        assertTrue(disposition.contains(
                "filename*=UTF-8''%E6%8A%A5%E5%91%8A%202026.pdf"), disposition);
        assertEquals(String.valueOf(DownloadFixtures.RAW.length), header(response, "Content-Length"));
    }

    @Test
    void inlineRawBodyIsNotSerializedAsJson() throws Exception {
        HttpResponse<byte[]> response = get("/download/inline");
        assertEquals(200, response.statusCode());
        assertArrayEquals(DownloadFixtures.RAW, response.body());
        assertEquals("text/plain; charset=UTF-8", header(response, "Content-Type"));
        assertNull(header(response, "Content-Disposition"));
    }

    @Test
    void explicitResponseBodyOverridesReturnValueAndKeepsCustomHeader() throws Exception {
        HttpResponse<byte[]> response = get("/download/explicit");
        assertEquals(200, response.statusCode());
        assertArrayEquals(DownloadFixtures.RAW, response.body());
        assertEquals("application/x-custom", header(response, "Content-Type"));
        assertTrue(header(response, "Content-Disposition").contains("filename=\"export.bin\""));
        assertFalse(new String(response.body(), StandardCharsets.UTF_8).contains("ignored"));
    }

    @Test
    void jsonContentTypeCanBeOverriddenByHeader() throws Exception {
        HttpResponse<byte[]> response = get("/download/custom-type");
        assertEquals(200, response.statusCode());
        assertEquals("application/x-custom", header(response, "Content-Type"));
        assertEquals("{\"ok\":true}", new String(response.body(), StandardCharsets.UTF_8));
    }

    @Test
    void streamedFileKeepsBytesAndContentLength() throws Exception {
        HttpResponse<byte[]> response = get("/download/stream");
        assertEquals(200, response.statusCode());
        assertEquals(String.valueOf(DownloadFixtures.PAYLOAD.length), header(response, "Content-Length"));
        assertArrayEquals(DownloadFixtures.PAYLOAD, response.body());
        String disposition = header(response, "Content-Disposition");
        assertTrue(disposition.contains("filename*=UTF-8''"), disposition);
        assertTrue(disposition.contains("%E5%A4%A7%E6%96%87%E4%BB%B6.bin"), disposition);
    }

    @Test
    void unknownLengthStreamUsesChunkedEncoding() throws Exception {
        HttpResponse<byte[]> response = get("/download/chunked");
        assertEquals(200, response.statusCode());
        assertEquals("chunked", header(response, "Transfer-Encoding"));
        assertArrayEquals(DownloadFixtures.PAYLOAD, response.body());
        assertTrue(header(response, "Content-Disposition").contains("filename=\"chunk.bin\""));
    }

    @Test
    void headRequestKeepsHeadersButDropsBody() throws Exception {
        HttpResponse<byte[]> response = head("/download/stream");
        assertEquals(200, response.statusCode());
        assertEquals(0, response.body().length);
        assertEquals(String.valueOf(DownloadFixtures.PAYLOAD.length), header(response, "Content-Length"));
        assertTrue(header(response, "Content-Disposition").startsWith("attachment"));
    }

    private static HttpResponse<byte[]> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.url(path)))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private static HttpResponse<byte[]> head(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.url(path)))
                .timeout(Duration.ofSeconds(30))
                .method("HEAD", HttpRequest.BodyPublishers.noBody())
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse(null);
    }
}
