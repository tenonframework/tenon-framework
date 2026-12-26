package com.example.bench.springboot4.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the same interceptor chain as Tenon example-mvc.
 *
 * @author Tang
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final TimingInterceptor timingInterceptor;
    private final AuthInterceptor authInterceptor;

    public WebConfig(TimingInterceptor timingInterceptor, AuthInterceptor authInterceptor) {
        this.timingInterceptor = timingInterceptor;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(timingInterceptor).order(10);
        registry.addInterceptor(authInterceptor).order(20).addPathPatterns("/users/secure");
    }
}
