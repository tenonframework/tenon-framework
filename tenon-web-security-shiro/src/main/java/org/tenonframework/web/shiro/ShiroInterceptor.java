package org.tenonframework.web.shiro;

import com.google.inject.Inject;
import com.google.inject.Injector;
import org.apache.shiro.mgt.SecurityManager;
import org.apache.shiro.session.InvalidSessionException;
import org.apache.shiro.session.Session;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.PathMatcher;
import org.tenonframework.web.route.Route;

/**
 * Binds a Shiro {@link Subject} to the business thread and writes the session cookie back.
 *
 * <p>Access control runs earlier in {@link ShiroAccessFilter} so that request filters which
 * short-circuit before route matching (static resources, Swagger UI and OpenAPI documents)
 * are subject to the same Shiro filter chains. This interceptor keeps the subject bound on
 * the thread that invokes the controller, which makes {@code SecurityUtils.getSubject()}
 * available to application code. {@link #finalProcess(Context, Route, Throwable)} always
 * removes the thread-local state so pooled threads never leak a subject into the next request.</p>
 *
 * <p>Native Shiro sessions are bridged to HTTP through a configurable cookie. On login the
 * interceptor writes a {@code Set-Cookie} header with the new session id; subsequent requests
 * rebuild the subject from that id through {@link org.apache.shiro.subject.support.DefaultSubjectContext#setSessionId}.</p>
 *
 * @author Tang
 */
public final class ShiroInterceptor implements Interceptor {

    private static final String SET_COOKIE = "Set-Cookie";

    private final ShiroAccessControl accessControl;

    /**
     * Creates the interceptor, resolving configuration, realms and security manager from the
     * container or {@code config.yml}.
     * @param injector the injector used to discover user contributions
     */
    @Inject
    public ShiroInterceptor(Injector injector) {
        this(ShiroSecurityManagerFactory.resolveConfiguration(injector), injector);
    }

    private ShiroInterceptor(ShiroConfiguration configuration, Injector injector) {
        this(configuration, ShiroSecurityManagerFactory.create(injector, configuration));
    }

    /**
     * Creates the interceptor with an explicit configuration and security manager.
     * Useful for direct construction and tests.
     * @param configuration the configuration
     * @param securityManager the security manager
     */
    public ShiroInterceptor(ShiroConfiguration configuration, SecurityManager securityManager) {
        this.accessControl = new ShiroAccessControl(configuration, securityManager);
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public ShiroConfiguration getConfiguration() {
        return accessControl.configuration();
    }

    /**
     * Returns the security manager in use.
     * @return the manager
     */
    public SecurityManager getSecurityManager() {
        return accessControl.securityManager();
    }

    ShiroAccessControl accessControl() {
        return accessControl;
    }

    @Override
    public PathMatcher pathMatcher() {
        return accessControl.pathMatcher();
    }

    @Override
    public boolean matches(Context context, Route route) {
        PathMatcher matcher = pathMatcher();
        return accessControl.configuration().isEnabled() && matcher != null
                && matcher.match(context.request().path());
    }

    /**
     * Creates and binds the subject on the business thread.
     * @param context the current web context
     * @param route the matched route
     * @return {@code true} always; denial is handled by {@link ShiroAccessFilter}
     */
    @Override
    public boolean beforeHandle(Context context, Route route) {
        Request request = context.request();
        String sessionId = request.cookies().get(accessControl.configuration().getSessionCookieName());
        Subject subject = accessControl.createSubject(request, sessionId);
        ThreadContext.bind(accessControl.securityManager());
        ThreadContext.bind(subject);
        return true;
    }

    /**
     * Writes the session cookie when a new native session exists, then clears all thread-local
     * Shiro state. Always executed, including for denied requests.
     * @param context the current web context
     * @param route the matched route
     * @param error the thrown error, or {@code null} on a clean execution
     */
    @Override
    public void finalProcess(Context context, Route route, Throwable error) {
        try {
            Subject subject = ThreadContext.getSubject();
            if (subject == null || context.response().header(SET_COOKIE) != null) {
                return;
            }
            String requestId = context.request().cookies().get(
                    accessControl.configuration().getSessionCookieName());
            accessControl.rotateSession(subject, requestId);
            Session session = subject.getSession(false);
            if (session == null) {
                return;
            }
            String currentId = String.valueOf(session.getId());
            if (!currentId.equals(requestId)) {
                context.response().header(SET_COOKIE, accessControl.sessionCookie(currentId));
            }
        } catch (InvalidSessionException ignored) {
            // Session expired or was stopped during logout; nothing to write back.
        } finally {
            ThreadContext.remove();
        }
    }

    @Override
    public int order() {
        return Integer.MIN_VALUE + 50; // Bind the subject before application interceptors run.
    }
}
