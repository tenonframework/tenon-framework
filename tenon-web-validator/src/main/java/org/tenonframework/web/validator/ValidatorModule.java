package org.tenonframework.web.validator;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the JSR-303 argument validator.
 *
 * <p>{@link ValidatorConfiguration} is deliberately left unbound so a user-declared {@code @Bean}
 * of that type can be contributed without a duplicate-binding error.
 * {@link Jsr303ArgumentValidator} resolves the configuration from the injector at construction
 * time, preferring such a {@code @Bean} over {@code config.yml} settings.</p>
 *
 * <p>Only the concrete class is bound, not the {@code ArgumentValidator} interface. This mirrors
 * the CORS module: binding both would make Guice expose two bindings assignable to the interface,
 * and {@code getBeansOfType(ArgumentValidator.class)} would collect the validator twice.</p>
 *
 * @author Tang
 */
public final class ValidatorModule extends AbstractModule {

    /**
     * Creates a new ValidatorModule.
     */
    public ValidatorModule() {
    }

    /**
     * Configures the validator bindings.
     */
    @Override
    protected void configure() {
        bind(Jsr303ArgumentValidator.class).in(Scopes.SINGLETON);
    }
}
