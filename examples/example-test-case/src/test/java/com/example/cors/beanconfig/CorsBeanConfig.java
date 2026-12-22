package com.example.cors.beanconfig;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.cors.CorsConfiguration;

/**
 * Provides a CORS configuration through a {@code @Bean} factory method.
 *
 * @author Tang
 */
@Config
public class CorsBeanConfig {

    /**
     * Creates a restrictive CORS configuration that must take precedence over config.yml.
     * @return the configuration
     */
    @Bean
    public CorsConfiguration corsConfiguration() {
        return new CorsConfiguration()
                .setAllowedOrigins("https://from-bean.example.com")
                .setAllowedMethods("GET", "POST")
                .setAllowedHeaders("X-Bean")
                .setExposedHeaders("X-Bean-Exposed")
                .setAllowCredentials(true)
                .setMaxAge(123);
    }
}
