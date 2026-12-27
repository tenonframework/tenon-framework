package com.example.graceful;

import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;

import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies graceful shutdown semantics: an in-flight request is drained before the container
 * closes, its response is written back while container worker threads are still alive, and the
 * application context is closed only after that drain completes.
 *
 * <p>Run with:</p>
 * <pre>
 * mvn -pl examples/example-test-case -am test -Dtest=GracefulShutdownTest
 * </pre>
 *
 * @author Tang
 */
class GracefulShutdownTest {

    @Test
    void inFlightRequestIsDrainedBeforeServerStops() throws Exception {
        TenonHttpServer server = TenonHttpServer.start(GracefulShutdownTest.class,
                "com.example.graceful");

        CompletableFuture<HttpResponse<String>> request = CompletableFuture.supplyAsync(() -> {
            try {
                return server.get("/graceful/slow");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });

        // Wait until the request is actually executing on the container worker thread.
        assertTrue(GracefulController.ENTERED.await(5, TimeUnit.SECONDS),
                "the slow request should reach the container worker thread");

        // stop() drains in-flight work and therefore blocks while the request is still parked.
        AtomicBoolean stopReturned = new AtomicBoolean(false);
        Thread stopper = new Thread(() -> {
            server.server().stop();
            stopReturned.set(true);
        }, "test-stopper");
        stopper.start();

        // While the in-flight request is parked, stop() must still be waiting for the
        // container to drain the exchange.
        Thread.sleep(400);
        assertTrue(!stopReturned.get(),
                "stop() must wait for the in-flight request to drain before returning");
        assertTrue(!GracefulController.FINISHED.get(),
                "the in-flight request is still parked and must not be interrupted");

        // Release the in-flight request; it should complete and write its response back.
        GracefulController.RELEASE.countDown();

        stopper.join(10_000);
        assertTrue(stopReturned.get(), "stop() should return after the request drains");

        HttpResponse<String> response = request.get(5, TimeUnit.SECONDS);
        assertEquals(200, response.statusCode(), "the in-flight request must still succeed");
        assertTrue(response.body().contains("drained"),
                "the response must be written back while the container is still alive");
        assertTrue(GracefulController.FINISHED.get(),
                "the controller must have finished before stop() returned and context closed");
    }
}
