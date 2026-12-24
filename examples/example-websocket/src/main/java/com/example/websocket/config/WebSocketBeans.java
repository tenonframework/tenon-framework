package com.example.websocket.config;

import com.example.websocket.endpoint.EchoEndpoint;
import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.websocket.WebSocketHandler;

/**
 * Programmatic endpoint registration. The framework discovers every container bean
 * assignable to {@link WebSocketHandler}, regardless of whether it came from
 * {@code @Component} scanning or a {@code @Bean} factory method.
 *
 * <p>A {@code @Bean} returning {@link org.tenonframework.web.websocket.WebSocketConfiguration}
 * could be declared here too; it would take priority over {@code web.websocket} in
 * {@code config.yml}. This example keeps all settings in YAML instead.</p>
 *
 * @author Tang
 */
@Config
public class WebSocketBeans {

    /**
     * Registers the echo endpoint without a {@code @Component} annotation.
     * @return the endpoint
     */
    @Bean
    public WebSocketHandler echoEndpoint() {
        return new EchoEndpoint();
    }
}
