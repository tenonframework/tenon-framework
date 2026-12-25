package com.example.lifecycle;


import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A bean created by an {@code @Bean} factory method that records destruction.
 *
 * @author Tang
 */
public class LifecycleBeanProbe {

    /** Counts @PostConstruct invocations across the JVM. */
    public static final AtomicInteger INIT_COUNT = new AtomicInteger();
    /** Counts @PreDestroy invocations across the JVM. */
    public static final AtomicInteger DESTROY_COUNT = new AtomicInteger();

    /**
     * Records initialization.
     */
    @PostConstruct
    public void startup() {
        INIT_COUNT.incrementAndGet();
    }

    /**
     * Records destruction.
     */
    @PreDestroy
    public void cleanup() {
        DESTROY_COUNT.incrementAndGet();
    }
}
