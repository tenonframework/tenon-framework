package com.example.graceful;

import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Test-only controller exposing a controllable slow endpoint used to verify graceful shutdown.
 * The test uses {@link #ENTERED} to detect that a request reached the container worker thread and
 * {@link #RELEASE} to let it finish, so shutdown can be observed while a request is in flight.
 *
 * @author Tang
 */
@Controller
@Path("/graceful")
public class GracefulController {

    /** Counted down once the slow request has entered the business thread. */
    public static final CountDownLatch ENTERED = new CountDownLatch(1);
    /** The slow request waits on this latch before returning. */
    public static volatile CountDownLatch RELEASE = new CountDownLatch(1);
    /** Set to true once the slow request has finished its controller logic. */
    public static final AtomicBoolean FINISHED = new AtomicBoolean(false);

    /**
     * Blocks until the test releases it, then returns a marker.
     * @return the response body
     * @throws InterruptedException if interrupted while waiting
     */
    @GET
    @Path("/slow")
    public String slow() throws InterruptedException {
        ENTERED.countDown();
        CountDownLatch release = RELEASE;
        if (release != null) {
            release.await(10, TimeUnit.SECONDS);
        }
        FINISHED.set(true);
        return "drained";
    }
}
