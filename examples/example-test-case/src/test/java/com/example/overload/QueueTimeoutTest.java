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
 * Verifies that a request waiting longer than {@code app.biz-queue-timeout-millis} in the
 * business queue is removed and answered with HTTP 503 (plus {@code Retry-After}) without
 * executing the controller, even while the business thread stays blocked.
 *
 * <p>Run with:</p>
 * <pre>
 * mvn -pl examples/example-test-case -am test -Dtest=QueueTimeoutTest
 * </pre>
 *
 * @author Tang
 */
@TenonTest(properties = {
        "app.biz-threads=1",
        "app.biz-queue-capacity=10",
        "app.biz-queue-timeout-millis=150"
})
class QueueTimeoutTest {

    @Test
    void queuedRequestTimesOutWith503() throws Exception {
        OverloadController.reset();
        try (TenonHttpServer server = TenonHttpServer.start(
                QueueTimeoutTest.class, "com.example.overload")) {
            // Request 1 occupies the only business thread until the end of the test.
            CompletableFuture<HttpResponse<String>> held = CompletableFuture.supplyAsync(() -> {
                try {
                    return server.get("/overload/hold");
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            assertTrue(OverloadController.ENTERED.await(5, TimeUnit.SECONDS),
                    "the first request should reach the business thread");

            // Request 2 enters the queue, waits 150ms, and is removed by the event-loop timer.
            HttpResponse<String> timedOut = server.get("/overload/hold");
            assertEquals(503, timedOut.statusCode());
            assertTrue(timedOut.body().contains("request queue timeout"),
                    "timeout response should explain the rejection: " + timedOut.body());
            assertEquals("1", timedOut.headers().firstValue("Retry-After").orElse(null));

            OverloadController.RELEASE.countDown();
            assertEquals(200, held.get(5, TimeUnit.SECONDS).statusCode());
            assertEquals(1, OverloadController.EXECUTED.get(),
                    "the timed-out request must never execute controller logic");
        }
    }
}
