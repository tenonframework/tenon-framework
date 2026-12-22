package com.example.validator.beanconfig;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.validator.ValidatorConfiguration;

/**
 * Provides a validator configuration through a {@code @Bean} factory method.
 *
 * @author Tang
 */
@Config
public class ValidatorBeanConfig {

    /**
     * Creates a fail-fast configuration that must take precedence over config.yml.
     * @return the configuration
     */
    @Bean
    public ValidatorConfiguration validatorConfiguration() {
        return new ValidatorConfiguration().setEnabled(true).setFailFast(true);
    }
}
