package org.tenonframework.doc.swagger.ui;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the embedded Swagger UI filter as a singleton.
 *
 * <p>{@link SwaggerUiConfiguration} is deliberately left unbound so that a user-declared
 * {@code @Bean} of that type can override {@code config.yml} without a duplicate-binding error.</p>
 *
 * @author Tang
 */
public final class SwaggerUiModule extends AbstractModule {

    /**
     * Creates a new SwaggerUiModule.
     */
    public SwaggerUiModule() {
    }

    @Override
    protected void configure() {
        bind(SwaggerUiFilter.class).in(Scopes.SINGLETON);
    }
}
