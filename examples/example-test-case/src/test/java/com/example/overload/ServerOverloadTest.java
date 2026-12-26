package com.example.overload;

import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a bounded business queue rejects excess traffic with HTTP 503 and
 * {@code Retry-After} instead of growing without limit, and that admitted requests
 * complete normally once capacity is released.
 *
 * <p>Run with:</p>
 * <pre>
 * mvn -pl examples/example-test-case -am test -Dtest=ServerOverloadTest
 * </pre>
 *
 * @author Tang
 */
@TenonTest(properties = {
        "app.biz-threads=1",
        "app.biz-queue-capacity=1",
        "app.biz-queue-timeout-millis=0"
})
class ServerOverloadTest {

    @Test
    void fullQueueFailsFastWith503() throws Exception {
        OverloadController.reset();
        try (TenonHttpServer server = TenonHttpServer.start(
                ServerOverloadTest.class, "com.example.overload")) {
            // Request 1 occupies the only business thread.
            CompletableFuture<HttpResponse<String>> held = getAsync(server);
            assertTrue(OverloadController.ENTERED.await(5, TimeUnit.SECONDS),
                    "the first request should reach the business thread");

            // Request 2 occupies the only queue slot.
            CompletableFuture<HttpResponse<String>> queued = getAsync(server);
            Thread.sleep(150);

            // Request 3 must be rejected immediately rather than queued.
            long start = System.nanoTime();
            HttpResponse<String> rejected = server.get("/overload/hold");
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertEquals(503, rejected.statusCode());
            assertTrue(rejected.body().contains("server overloaded"),
                    "overload response should explain the rejection: " + rejected.body());
            assertEquals("1", rejected.headers().firstValue("Retry-After").orElse(null));
            assertTrue(elapsedMs < 1000, "rejection should be fast, took " + elapsedMs + "ms");

            OverloadController.RELEASE.countDown();
            assertEquals(200, held.get(5, TimeUnit.SECONDS).statusCode());
            assertEquals(200, queued.get(5, TimeUnit.SECONDS).statusCode());
            assertEquals(2, OverloadController.EXECUTED.get(),
                    "rejected request must not execute controller logic");
        }
    }

    private static CompletableFuture<HttpResponse<String>> getAsync(TenonHttpServer server) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return server.get("/overload/hold");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
