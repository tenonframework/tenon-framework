package com.example.lifecycle;

import org.tenonframework.ioc.mark.Destroy;
import org.tenonframework.ioc.mark.Init;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A bean created by an {@code @Bean} factory method that records destruction.
 *
 * @author Tang
 */
public class LifecycleBeanProbe {

    /** Counts @Init invocations across the JVM. */
    public static final AtomicInteger INIT_COUNT = new AtomicInteger();
    /** Counts @Destroy invocations across the JVM. */
    public static final AtomicInteger DESTROY_COUNT = new AtomicInteger();

    /**
     * Records initialization.
     */
    @Init
    public void startup() {
        INIT_COUNT.incrementAndGet();
    }

    /**
     * Records destruction.
     */
    @Destroy
    public void cleanup() {
        DESTROY_COUNT.incrementAndGet();
    }
}
