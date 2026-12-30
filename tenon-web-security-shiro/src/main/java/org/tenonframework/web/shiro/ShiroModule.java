package org.tenonframework.web.shiro;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;

/**
 * Guice module that registers the Shiro interceptor.
 *
 * <p>Only the concrete access filter and interceptor are bound, as singletons.
 * {@link ShiroConfiguration}, {@link org.apache.shiro.realm.Realm},
 * {@link org.apache.shiro.authc.credential.CredentialsMatcher} and
 * {@link org.apache.shiro.mgt.SecurityManager} are deliberately left unbound so that
 * user-declared {@code @Bean} contributions can be discovered by
 * {@link ShiroSecurityManagerFactory} without duplicate-binding errors.</p>
 *
 * @author Tang
 */
public final class ShiroModule extends AbstractModule {

    /**
     * Creates a new ShiroModule.
     */
    public ShiroModule() {
    }

    /**
     * Configures the Shiro bindings.
     */
    @Override
    protected void configure() {
        bind(ShiroInterceptor.class).in(Scopes.SINGLETON);
        bind(ShiroAccessFilter.class).in(Scopes.SINGLETON);
    }
}
