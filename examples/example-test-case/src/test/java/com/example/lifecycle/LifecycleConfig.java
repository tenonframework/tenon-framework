package com.example.lifecycle;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;

/**
 * Factory bean configuration for lifecycle tests.
 *
 * @author Tang
 */
@Config
public class LifecycleConfig {

    /**
     * Creates a bean whose {@code @PreDestroy} method should be detected.
     * @return the probe bean
     */
    @Bean
    public LifecycleBeanProbe lifecycleBeanProbe() {
        return new LifecycleBeanProbe();
    }
}
