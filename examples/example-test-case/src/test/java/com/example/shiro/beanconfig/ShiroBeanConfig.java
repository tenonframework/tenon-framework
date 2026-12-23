package com.example.shiro.beanconfig;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.shiro.ShiroConfiguration;

/**
 * Programmatic Shiro configuration supplied as a {@code @Bean}, replacing the config.yml section.
 *
 * @author Tang
 */
@Config
public class ShiroBeanConfig {

    /**
     * Provides a bean-based configuration under distinct path patterns.
     * @return the configuration
     */
    @Bean
    public ShiroConfiguration shiroConfiguration() {
        return new ShiroConfiguration()
                .setEnabled(true)
                .setSessionCookieName("BEANSID")
                .addUser(new ShiroConfiguration.UserDefinition("beanie", "beanpwd", "reader"))
                .addRole("reader", java.util.Arrays.asList("bean:read"))
                .addFilterChain("/bean/public", "anon")
                .addFilterChain("/bean/secure", "authc");
    }
}
