package org.tenonframework.web.staticres;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the static resource request filter.
 *
 * <p>Only the filter implementation is bound, as a singleton. {@link StaticConfiguration} is
 * deliberately left unbound so that a user-declared {@code @Bean} of that type can be contributed
 * without a duplicate-binding error. The filter resolves its configuration from the injector at
 * construction time, preferring such a {@code @Bean} over {@code config.yml} settings.</p>
 *
 * <p>The filter is bound by its concrete type rather than linked from {@code RequestFilter},
 * because {@code GuiceBeanFactory.getBeansOfType} discovers beans by scanning binding keys;
 * a linked binding would expose two matching keys and register the filter twice.</p>
 *
 * @author Tang
 */
public final class StaticModule extends AbstractModule {

    /**
     * Creates a new StaticModule.
     */
    public StaticModule() {
    }

    /**
     * Configures the static resource bindings.
     */
    @Override
    protected void configure() {
        bind(StaticResourceFilter.class).in(Scopes.SINGLETON);
    }
}
