package org.tenonframework.web.shiro;

import org.apache.shiro.mgt.SecurityManager;
import org.apache.shiro.session.InvalidSessionException;
import org.apache.shiro.session.Session;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.subject.support.DefaultSubjectContext;
import org.apache.shiro.util.ThreadContext;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.route.PathMatcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared Shiro chain resolution and subject creation for the pre-routing access filter and the
 * business-thread interceptor.
 *
 * <p>Keeping a single chain evaluator ensures that short-circuiting {@code RequestFilter}s
 * (static resources, Swagger UI and OpenAPI docs) enforce exactly the same rules as routed
 * controllers. {@link #authorize(Request, Response)} binds the subject to {@link ThreadContext}
 * only for the duration of the check and always removes it, so container worker threads never
 * retain a subject from an earlier request.</p>
 *
 * @author Tang
 */
final class ShiroAccessControl {

    private static final Log LOG = LogFactory.getLog(ShiroAccessControl.class);
    private static final String SET_COOKIE = "Set-Cookie";
    private static final String ERROR = "error";
    private static final String UNAUTHENTICATED = "unauthenticated";
    private static final String UNAUTHORIZED = "unauthorized";
    private static final String ROTATED_ATTRIBUTE = "tenon.shiro.session.rotated";

    private final ShiroConfiguration configuration;
    private final SecurityManager securityManager;
    private final List<ChainEntry> chains;
    private final PathMatcher pathMatcher;

    ShiroAccessControl(ShiroConfiguration configuration, SecurityManager securityManager) {
        this.configuration = configuration == null ? new ShiroConfiguration() : configuration;
        this.securityManager = securityManager;
        this.chains = buildChains(this.configuration);
        List<String> patterns = new ArrayList<>();
        for (ChainEntry entry : chains) {
            patterns.add(entry.pattern);
        }
        this.pathMatcher = patterns.isEmpty() ? null : PathMatcher.build().include(patterns);
    }

    ShiroConfiguration configuration() {
        return configuration;
    }

    SecurityManager securityManager() {
        return securityManager;
    }

    PathMatcher pathMatcher() {
        return pathMatcher;
    }

    /**
     * Creates a subject from the native session id carried by the request cookie.
     * @param request the request
     * @param sessionId the session id, may be {@code null}
     * @return the subject
     */
    Subject createSubject(Request request, String sessionId) {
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
     * Evaluates the first matching filter chain for the request path.
     * @param request the request
     * @param response the response to populate on denial
     * @return {@code true} when the request is allowed, {@code false} when denied
     */
    boolean authorize(Request request, Response response) {
        String sessionId = request.cookies().get(configuration.getSessionCookieName());
        Subject subject = createSubject(request, sessionId);
        ThreadContext.bind(securityManager);
        ThreadContext.bind(subject);
        try {
            List<ShiroChainRule> rules = matchingRules(request.path());
            for (int i = 0; i < rules.size(); i++) {
                ShiroChainRule rule = rules.get(i);
                String name = rule.getName();
                if (ShiroChainRule.ANON.equals(name)) {
                    // anon terminates a Shiro chain; allowing rules after it would silently
                    // skip authentication and authorization checks. Fail closed instead.
                    return i == rules.size() - 1 || denyUnauthorized(response);
                }
                if (ShiroChainRule.AUTHC.equals(name)) {
                    if (!subject.isAuthenticated()) {
                        return denyUnauthenticated(response);
                    }
                } else if (ShiroChainRule.USER.equals(name)) {
                    if (subject.getPrincipal() == null) {
                        return denyUnauthenticated(response);
                    }
                } else if (ShiroChainRule.GUEST.equals(name)) {
                    if (subject.getPrincipal() != null) {
                        return denyUnauthorized(response);
                    }
                } else if (ShiroChainRule.ROLES.equals(name)) {
                    if (!rule.getValues().isEmpty() && !subject.hasAllRoles(rule.getValues())) {
                        return denyUnauthorized(response);
                    }
                } else if (ShiroChainRule.PERMS.equals(name)) {
                    if (!rule.getValues().isEmpty()
                            && !subject.isPermittedAll(rule.getValues().toArray(new String[0]))) {
                        return denyUnauthorized(response);
                    }
                } else if (ShiroChainRule.LOGOUT.equals(name)) {
                    subject.logout();
                    expireCookie(response);
                    LOG.debug("Shiro subject logged out for " + request.path());
                } else {
                    LOG.warn("Rejecting request due to unknown Shiro chain rule: " + name);
                    return denyUnauthorized(response);
                }
            }
            return true;
        } finally {
            ThreadContext.remove();
        }
    }

    /**
     * Rotates the session id after authentication on the same request, preserving session
     * attributes, so a pre-authentication session id cannot be fixed by an attacker.
     * @param subject the authenticated subject
     * @param requestSessionId the session id carried by the request cookie
     */
    void rotateSession(Subject subject, String requestSessionId) {
        if (subject == null || !subject.isAuthenticated()
                || requestSessionId == null || requestSessionId.isEmpty()) {
            return;
        }
        Session session = subject.getSession(false);
        if (session == null || !requestSessionId.equals(String.valueOf(session.getId()))
                || Boolean.TRUE.equals(session.getAttribute(ROTATED_ATTRIBUTE))) {
            return;
        }
        Map<Object, Object> attributes = new LinkedHashMap<>();
        for (Object key : session.getAttributeKeys()) {
            attributes.put(key, session.getAttribute(key));
        }
        try {
            session.stop();
        } catch (InvalidSessionException ignored) {
            // Session was already stopped by the application during login.
        }
        Session fresh = subject.getSession(true);
        for (Map.Entry<Object, Object> entry : attributes.entrySet()) {
            if (!ROTATED_ATTRIBUTE.equals(entry.getKey())) {
                fresh.setAttribute(entry.getKey(), entry.getValue());
            }
        }
        fresh.setAttribute(ROTATED_ATTRIBUTE, Boolean.TRUE);
        LOG.debug("Rotated Shiro session id after login");
    }

    String sessionCookie(String sessionId) {
        return configuration.getSessionCookieName() + "=" + sessionId
                + "; Path=/; HttpOnly; SameSite=Lax" + cookieSecureSuffix();
    }

    void expireCookie(Response response) {
        response.header(SET_COOKIE, configuration.getSessionCookieName()
                + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax" + cookieSecureSuffix());
    }

    private String cookieSecureSuffix() {
        return configuration.isSessionCookieSecure() ? "; Secure" : "";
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

    private boolean denyUnauthenticated(Response response) {
        String loginUrl = configuration.getLoginUrl();
        if (loginUrl != null) {
            response.redirect(loginUrl);
        } else {
            response.status(401);
            response.body(Collections.singletonMap(ERROR, UNAUTHENTICATED));
        }
        return false;
    }

    private boolean denyUnauthorized(Response response) {
        String unauthorizedUrl = configuration.getUnauthorizedUrl();
        if (unauthorizedUrl != null) {
            response.redirect(unauthorizedUrl);
        } else {
            response.status(403);
            response.body(Collections.singletonMap(ERROR, UNAUTHORIZED));
        }
        return false;
    }

    private static List<ChainEntry> buildChains(ShiroConfiguration configuration) {
        List<ChainEntry> result = new ArrayList<>();
        for (Map.Entry<String, List<ShiroChainRule>> entry
                : configuration.getFilterChains().entrySet()) {
            result.add(new ChainEntry(entry.getKey(), entry.getValue()));
        }
        return result;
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
