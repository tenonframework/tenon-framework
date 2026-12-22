package org.tenonframework.web.i18n;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the i18n message source and request filter.
 *
 * <p>{@link I18nConfiguration} is deliberately left unbound so a user-declared {@code @Bean}
 * of that type can be contributed without a duplicate-binding error. {@link DefaultMessageSource}
 * resolves the configuration from the injector at construction time, preferring such a
 * {@code @Bean} over {@code config.yml} settings.</p>
 *
 * @author Tang
 */
public final class I18nModule extends AbstractModule {

    /**
     * Creates a new I18nModule.
     */
    public I18nModule() {
    }

    /**
     * Configures the i18n bindings.
     */
    @Override
    protected void configure() {
        bind(MessageSource.class).to(DefaultMessageSource.class).in(Scopes.SINGLETON);
        bind(I18nFilter.class).in(Scopes.SINGLETON);
    }
}
