package com.example.staticres.beanconfig;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.staticres.StaticConfiguration;

/**
 * Programmatic static configuration supplied as a {@code @Bean}. It deliberately overrides the
 * config.yml settings and uses a {@code file:} location so the bean takes precedence.
 *
 * @author Tang
 */
@Config
public class StaticBeanConfig {

    /**
     * Provides a bean-based configuration under a distinct path pattern.
     * @return the configuration
     */
    @Bean
    public StaticConfiguration staticConfiguration() {
        String dir = System.getProperty("java.io.tmpdir", "/tmp") + "/tenon-static-dist";
        return new StaticConfiguration()
                .setEnabled(true)
                .setPathPattern("/files/**")
                .setLocations("file:" + dir + "/**")
                .setCacheSeconds(0L);
    }
}
