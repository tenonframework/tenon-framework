package org.tenonframework.web.shiro;

import com.google.inject.Inject;
import com.google.inject.Injector;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.mgt.SecurityManager;
import org.apache.shiro.session.InvalidSessionException;
import org.apache.shiro.session.Session;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.subject.support.DefaultSubjectContext;
import org.apache.shiro.util.ThreadContext;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.PathMatcher;
import org.tenonframework.web.route.Route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Binds a Shiro {@link Subject} to the business thread and enforces the configured filter chains.
 *
 * <p>Tenon runs request filters on the container IO/worker thread but controllers and interceptors on an
 * isolated business pool. Shiro's {@link ThreadContext} is thread-local, so this integration is
 * an {@link Interceptor} rather than a {@code RequestFilter}: the subject is created and bound on
 * the same thread that invokes the controller, which makes {@link SecurityUtils#getSubject()}
 * available to application code. {@link #finalProcess(Context, Route, Throwable)} always removes
 * the thread-local state so pooled threads never leak a subject into the next request.</p>
 *
 * <p>Native Shiro sessions are bridged to HTTP through a configurable cookie. On login the
 * interceptor writes a {@code Set-Cookie} header with the new session id; subsequent requests
 * rebuild the subject from that id through {@link DefaultSubjectContext#setSessionId}.</p>
 *
 * @author Tang
 */
public final class ShiroInterceptor implements Interceptor {

    private static final Log LOG = LogFactory.getLog(ShiroInterceptor.class);

    private static final String SET_COOKIE = "Set-Cookie";
    private static final String ERROR = "error";
    private static final String UNAUTHENTICATED = "unauthenticated";
    private static final String UNAUTHORIZED = "unauthorized";

    private final ShiroConfiguration configuration;
    private final SecurityManager securityManager;
    private final PathMatcher pathMatcher;
    private final List<ChainEntry> chains;

    /**
     * Creates the interceptor, resolving configuration, realms and security manager from the
     * container or {@code config.yml}.
     * @param injector the injector used to discover user contributions
     */
    @Inject
    public ShiroInterceptor(Injector injector) {
        this(resolve(injector));
    }

    private ShiroInterceptor(ShiroComponents components) {
        this(components.configuration, components.securityManager);
    }

    /**
     * Creates the interceptor with an explicit configuration and security manager.
     * Useful for direct construction and tests.
     * @param configuration the configuration
     * @param securityManager the security manager
     */
    public ShiroInterceptor(ShiroConfiguration configuration, SecurityManager securityManager) {
        this.configuration = configuration == null ? new ShiroConfiguration() : configuration;
        this.securityManager = securityManager;
        this.chains = buildChains(this.configuration);
        List<String> patterns = new ArrayList<>();
        for (ChainEntry entry : chains) {
            patterns.add(entry.pattern);
        }
        this.pathMatcher = patterns.isEmpty() ? null : PathMatcher.build().include(patterns);
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public ShiroConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Returns the security manager in use.
     * @return the manager
     */
    public SecurityManager getSecurityManager() {
        return securityManager;
    }

    @Override
    public PathMatcher pathMatcher() {
        return pathMatcher;
    }

    @Override
    public boolean matches(Context context, Route route) {
        return configuration.isEnabled() && pathMatcher != null
                && pathMatcher.match(context.request().path());
    }

    /**
     * Creates and binds the subject, then applies the first matching filter chain in order.
     * @param context the current web context
     * @param route the matched route
     * @return {@code false} when the request was denied
     */
    @Override
    public boolean beforeHandle(Context context, Route route) {
        Request request = context.request();
        String sessionId = request.cookies().get(configuration.getSessionCookieName());

        Subject subject = createSubject(request, sessionId);
        ThreadContext.bind(securityManager);
        ThreadContext.bind(subject);

        List<ShiroChainRule> rules = matchingRules(request.path());
        for (ShiroChainRule rule : rules) {
            String name = rule.getName();
            if (ShiroChainRule.ANON.equals(name)) {
                return true;
            }
            if (ShiroChainRule.AUTHC.equals(name)) {
                if (!subject.isAuthenticated()) {
                    return denyUnauthenticated(context);
                }
            } else if (ShiroChainRule.USER.equals(name)) {
                if (subject.getPrincipal() == null) {
                    return denyUnauthenticated(context);
                }
            } else if (ShiroChainRule.GUEST.equals(name)) {
                if (subject.getPrincipal() != null) {
                    return denyUnauthorized(context);
                }
            } else if (ShiroChainRule.ROLES.equals(name)) {
                if (!rule.getValues().isEmpty() && !subject.hasAllRoles(rule.getValues())) {
                    return denyUnauthorized(context);
                }
            } else if (ShiroChainRule.PERMS.equals(name)) {
                if (!rule.getValues().isEmpty()
                        && !subject.isPermittedAll(rule.getValues().toArray(new String[0]))) {
                    return denyUnauthorized(context);
                }
            } else if (ShiroChainRule.LOGOUT.equals(name)) {
                subject.logout();
                expireCookie(context.response());
                LOG.debug("Shiro subject logged out for " + request.path());
            } else {
                LOG.warn("Ignoring unknown Shiro chain rule: " + name);
            }
        }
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
            Session session = subject.getSession(false);
            if (session == null) {
                return;
            }
            String currentId = String.valueOf(session.getId());
            String requestId = context.request().cookies().get(configuration.getSessionCookieName());
            if (!currentId.equals(requestId)) {
                context.response().header(SET_COOKIE, sessionCookie(currentId));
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

    /**
     * Creates a subject from the native session id carried by the request cookie.
     * @param request the request
     * @param sessionId the session id, may be {@code null}
     * @return the subject
     */
    private Subject createSubject(Request request, String sessionId) {
        DefaultSubjectContext subjectContext = new DefaultSubjectContext();
        subjectContext.setSecurityManager(securityManager);
        subjectContext.setHost(request.realIp());
        if (sessionId != null && !sessionId.isEmpty()) {
            subjectContext.setSessionId(sessionId);
            try {
                return securityManager.createSubject(subjectContext);
            } catch (InvalidSessionException e) {
                LOG.debug("Ignoring expired Shiro session id");
            }
        }
        subjectContext.setSessionId(null);
        return securityManager.createSubject(subjectContext);
    }

    /**
     * Returns the rules of the first chain whose pattern matches the path.
     * @param path the request path
     * @return the rules, never {@code null}
     */
    private List<ShiroChainRule> matchingRules(String path) {
        String normalized = path == null ? "/" : path;
        for (ChainEntry entry : chains) {
            if (PathMatcher.antMatch(entry.pattern, normalized)) {
                return entry.rules;
            }
        }
        return Collections.emptyList();
    }

    private boolean denyUnauthenticated(Context context) {
        String loginUrl = configuration.getLoginUrl();
        if (loginUrl != null) {
            context.response().redirect(loginUrl);
        } else {
            context.response().status(401);
            context.response().body(Collections.singletonMap(ERROR, UNAUTHENTICATED));
        }
        return false;
    }

    private boolean denyUnauthorized(Context context) {
        String unauthorizedUrl = configuration.getUnauthorizedUrl();
        if (unauthorizedUrl != null) {
            context.response().redirect(unauthorizedUrl);
        } else {
            context.response().status(403);
            context.response().body(Collections.singletonMap(ERROR, UNAUTHORIZED));
        }
        return false;
    }

    private String sessionCookie(String sessionId) {
        return configuration.getSessionCookieName() + "=" + sessionId
                + "; Path=/; HttpOnly; SameSite=Lax";
    }

    private void expireCookie(Response response) {
        response.header(SET_COOKIE, configuration.getSessionCookieName()
                + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
    }

    private static ShiroComponents resolve(Injector injector) {
        ShiroConfiguration configuration = ShiroSecurityManagerFactory.resolveConfiguration(injector);
        return new ShiroComponents(configuration,
                ShiroSecurityManagerFactory.create(injector, configuration));
    }

    private static List<ChainEntry> buildChains(ShiroConfiguration configuration) {
        List<ChainEntry> result = new ArrayList<>();
        for (Map.Entry<String, List<ShiroChainRule>> entry
                : configuration.getFilterChains().entrySet()) {
            result.add(new ChainEntry(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    private static final class ShiroComponents {
        private final ShiroConfiguration configuration;
        private final SecurityManager securityManager;

        private ShiroComponents(ShiroConfiguration configuration, SecurityManager securityManager) {
            this.configuration = configuration;
            this.securityManager = securityManager;
        }
    }

    private static final class ChainEntry {
        private final String pattern;
        private final List<ShiroChainRule> rules;

        private ChainEntry(String pattern, List<ShiroChainRule> rules) {
            this.pattern = pattern;
            this.rules = rules == null ? Collections.emptyList() : rules;
        }
    }
}
