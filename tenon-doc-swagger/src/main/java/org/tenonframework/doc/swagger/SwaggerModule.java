package org.tenonframework.doc.swagger;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;
import com.google.inject.name.Names;

/**
 * Guice module that registers the OpenAPI documentation filter.
 *
 * <p>Only the filter is bound, as a singleton. {@link SwaggerConfiguration} is deliberately left
 * unbound so that a user-declared {@code @Bean} of that type can override {@code config.yml}
 * settings without a duplicate-binding error.</p>
 *
 * @author Tang
 */
public final class SwaggerModule extends AbstractModule {

    private final String[] basePackages;

    /**
     * Creates a new SwaggerModule.
     * @param basePackages the application component scan packages
     */
    public SwaggerModule(String[] basePackages) {
        this.basePackages = basePackages == null ? new String[0] : basePackages.clone();
    }

    @Override
    protected void configure() {
        bindConstant().annotatedWith(Names.named(SwaggerDocsFilter.BASE_PACKAGES_KEY))
                .to(String.join(",", basePackages));
        bind(SwaggerDocsFilter.class).in(Scopes.SINGLETON);
    }
}
