package org.tenonframework.web.shiro;

import com.google.inject.Inject;
import org.apache.shiro.mgt.SecurityManager;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.filter.RequestFilter;

/**
 * Pre-routing Shiro access filter that enforces the configured filter chains before any
 * short-circuiting {@link RequestFilter} can serve a response.
 *
 * <p>Static resources, Swagger UI and OpenAPI documents all return directly from request
 * filters. Running authorization here, ahead of those filters, prevents them from bypassing
 * Shiro rules such as {@code /**: authc}. On denial the filter writes a 401/403 body or a
 * redirect through the mutable response and returns {@code false} to short-circuit dispatch.</p>
 *
 * @author Tang
 */
public final class ShiroAccessFilter implements RequestFilter {

    private final ShiroConfiguration configuration;
    private final ShiroAccessControl accessControl;

    /**
     * Creates the filter sharing the configuration and security manager of the Shiro interceptor.
     * @param interceptor the resolved business-thread interceptor
     */
    @Inject
    public ShiroAccessFilter(ShiroInterceptor interceptor) {
        this(interceptor.getConfiguration(), interceptor.getSecurityManager());
    }

    /**
     * Creates the filter with an explicit configuration and security manager.
     * Useful for direct construction and tests.
     * @param configuration the configuration
     * @param securityManager the security manager
     */
    public ShiroAccessFilter(ShiroConfiguration configuration, SecurityManager securityManager) {
        this.configuration = configuration == null ? new ShiroConfiguration() : configuration;
        this.accessControl = new ShiroAccessControl(this.configuration, securityManager);
    }

    @Override
    public boolean matches(Request request) {
        return configuration.isEnabled() && !configuration.getFilterChains().isEmpty();
    }

    @Override
    public boolean filter(Context context) {
        return accessControl.authorize(context.request(), context.response());
    }

    @Override
    public int order() {
        // After CORS (Integer.MIN_VALUE), before static (+100), Swagger UI (+150) and docs (+200).
        return Integer.MIN_VALUE + 20;
    }
}
