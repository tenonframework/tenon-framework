package com.example.lifecycle;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.tenonframework.ioc.mark.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A component probe that records lifecycle callback invocations.
 *
 * @author Tang
 */
@Component
public class LifecycleProbe {

    /** Counts @PostConstruct invocations across the JVM. */
    public static final AtomicInteger INIT_COUNT = new AtomicInteger();
    /** Counts @PreDestroy invocations across the JVM. */
    public static final AtomicInteger DESTROY_COUNT = new AtomicInteger();

    /**
     * Records initialization.
     */
    @PostConstruct
    public void init() {
        INIT_COUNT.incrementAndGet();
    }

    /**
     * Records destruction.
     */
    @PreDestroy
    public void destroy() {
        DESTROY_COUNT.incrementAndGet();
    }
}
