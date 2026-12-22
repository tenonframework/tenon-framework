package com.example.lifecycle;

import org.tenonframework.ioc.mark.Component;
import org.tenonframework.ioc.mark.Destroy;
import org.tenonframework.ioc.mark.Init;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A component probe that records lifecycle callback invocations.
 *
 * @author Tang
 */
@Component
public class LifecycleProbe {

    /** Counts @Init invocations across the JVM. */
    public static final AtomicInteger INIT_COUNT = new AtomicInteger();
    /** Counts @Destroy invocations across the JVM. */
    public static final AtomicInteger DESTROY_COUNT = new AtomicInteger();

    /**
     * Records initialization.
     */
    @Init
    public void init() {
        INIT_COUNT.incrementAndGet();
    }

    /**
     * Records destruction.
     */
    @Destroy
    public void destroy() {
        DESTROY_COUNT.incrementAndGet();
    }
}
