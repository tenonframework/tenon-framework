package org.tenonframework.web.cors;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the CORS request filter.
 *
 * <p>Only the filter implementation is bound, as a singleton. {@link CorsConfiguration} is
 * deliberately left unbound so that a user-declared {@code @Bean} of that type can be
 * contributed by the core module without a duplicate-binding error. {@link CorsFilter}
 * resolves the configuration from the injector at construction time, preferring such a
 * {@code @Bean} over {@code config.yml} settings.</p>
 *
 * <p>The filter is bound by its concrete type rather than linked from {@code RequestFilter},
 * because {@code GuiceBeanFactory.getBeansOfType} discovers beans by scanning binding keys;
 * a linked binding would expose two matching keys and register the filter twice.</p>
 *
 * @author Tang
 */
public final class CorsModule extends AbstractModule {

    /**
     * Creates a new CorsModule.
     */
    public CorsModule() {
    }

    /**
     * Configures the CORS bindings.
     */
    @Override
    protected void configure() {
        bind(CorsFilter.class).in(Scopes.SINGLETON);
    }
}
