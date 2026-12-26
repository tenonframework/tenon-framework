package com.example.overload;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test-only controller exposing a controllable slow endpoint used to saturate the business
 * pool and verify bounded-queue overload protection.
 *
 * @author Tang
 */
@Controller
@Path("/overload")
public class OverloadController {

    /** Counted down once a request reaches the business thread. */
    public static volatile CountDownLatch ENTERED = new CountDownLatch(1);
    /** The slow request waits on this latch before returning. */
    public static volatile CountDownLatch RELEASE = new CountDownLatch(1);
    /** Number of requests that actually entered the controller. */
    public static final AtomicInteger EXECUTED = new AtomicInteger();

    /**
     * Resets the latches and execution counter between test cases.
     */
    public static void reset() {
        EXECUTED.set(0);
        ENTERED = new CountDownLatch(1);
        RELEASE = new CountDownLatch(1);
    }

    /**
     * Blocks until the test releases it, then returns a marker.
     * @return the response body
     * @throws InterruptedException if interrupted while waiting
     */
    @GET
    @Path("/hold")
    public String hold() throws InterruptedException {
        EXECUTED.incrementAndGet();
        ENTERED.countDown();
        CountDownLatch release = RELEASE;
        if (release != null) {
            release.await(10, TimeUnit.SECONDS);
        }
        return "ok";
    }
}
