package org.tenonframework.web.shiro;

import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.realm.SimpleAccountRealm;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for pre-routing Shiro authorization.
 *
 * @author Tang
 */
class ShiroAccessFilterTest {

    @AfterEach
    void clearThreadContext() {
        ThreadContext.remove();
    }

    @Test
    void deniesUnauthenticatedRequestBeforeShortCircuitFiltersAndCleansThreadContext() {
        DefaultSecurityManager manager = securityManager();
        ShiroConfiguration config = new ShiroConfiguration().addFilterChain("/**", "authc");
        ShiroAccessFilter filter = new ShiroAccessFilter(config, manager);

        assertTrue(filter.matches(request("GET", "/v3/api-docs", Collections.emptyMap())));
        assertTrue(filter.order() < Integer.MIN_VALUE + 100,
                "authorization must run before static resource and Swagger filters");

        CapturingResponse response = new CapturingResponse();
        boolean allowed = filter.filter(context("GET", "/v3/api-docs",
                Collections.emptyMap(), response));

        assertFalse(allowed);
        assertEquals(401, response.status);
        assertEquals("unauthenticated", ((Map<?, ?>) response.body).get("error"));
        assertNull(ThreadContext.getSubject(), "ThreadContext must not leak to container threads");
    }

    @Test
    void allowsAuthenticatedRequestAfterLogin() {
        DefaultSecurityManager manager = securityManager();
        String sessionId = login(manager);
        ShiroConfiguration config = new ShiroConfiguration().addFilterChain("/**", "authc");
        ShiroAccessFilter filter = new ShiroAccessFilter(config, manager);

        CapturingResponse response = new CapturingResponse();
        boolean allowed = filter.filter(context("GET", "/assets/app.js",
                cookies(sessionId), response));

        assertTrue(allowed);
        assertEquals(200, response.status);
        assertNull(ThreadContext.getSubject());
    }

    @Test
    void honorsAnonAndLogoutRules() {
        DefaultSecurityManager manager = securityManager();
        String sessionId = login(manager);
        ShiroConfiguration config = new ShiroConfiguration()
                .addFilterChain("/shiro/public", "anon")
                .addFilterChain("/shiro/logout", "logout")
                .addFilterChain("/**", "authc");
        ShiroAccessFilter filter = new ShiroAccessFilter(config, manager);

        CapturingResponse anon = new CapturingResponse();
        assertTrue(filter.filter(context("GET", "/shiro/public",
                Collections.emptyMap(), anon)));
        assertEquals(200, anon.status);

        CapturingResponse logout = new CapturingResponse();
        assertTrue(filter.filter(context("GET", "/shiro/logout",
                cookies(sessionId), logout)));
        assertNotNull(logout.headers.get("Set-Cookie"));

        CapturingResponse afterLogout = new CapturingResponse();
        assertFalse(filter.filter(context("GET", "/assets/app.js",
                cookies(sessionId), afterLogout)));
        assertEquals(401, afterLogout.status);
    }

    @Test
    void unknownRuleAndTrailingRulesAfterAnonFailClosed() {
        DefaultSecurityManager manager = securityManager();
        ShiroConfiguration unknown = new ShiroConfiguration()
                .addFilterChain("/**", "unknownRule");
        CapturingResponse unknownResponse = new CapturingResponse();
        assertFalse(new ShiroAccessFilter(unknown, manager).filter(
                context("GET", "/anything", Collections.emptyMap(), unknownResponse)));
        assertEquals(403, unknownResponse.status);

        ShiroConfiguration anonThenAuthc = new ShiroConfiguration()
                .addFilterChain("/**", "anon, authc");
        CapturingResponse anonResponse = new CapturingResponse();
        assertFalse(new ShiroAccessFilter(anonThenAuthc, manager).filter(
                context("GET", "/anything", Collections.emptyMap(), anonResponse)));
        assertEquals(403, anonResponse.status);
    }

    @Test
    void sessionCookieIncludesSecureByDefaultAndCanBeDisabled() {
        ShiroAccessControl secure = new ShiroAccessControl(new ShiroConfiguration(), securityManager());
        assertTrue(secure.sessionCookie("abc").contains("; Secure"));
        assertTrue(secure.sessionCookie("abc").contains("HttpOnly"));
        assertTrue(secure.sessionCookie("abc").contains("SameSite=Lax"));

        ShiroAccessControl plain = new ShiroAccessControl(
                new ShiroConfiguration().setSessionCookieSecure(false), securityManager());
        assertFalse(plain.sessionCookie("abc").contains("; Secure"));

        CapturingResponse expired = new CapturingResponse();
        secure.expireCookie(expired);
        assertTrue(expired.headers.get("Set-Cookie").contains("; Secure"));
    }

    @Test
    void loginRotatesSessionIdAndPreservesAttributes() {
        DefaultSecurityManager manager = securityManager();
        String oldId = login(manager);
        ShiroAccessControl access = new ShiroAccessControl(new ShiroConfiguration(), manager);
        Subject subject = access.createSubject(request("GET", "/", cookies(oldId)), oldId);
        subject.getSession().setAttribute("user", "admin");

        access.rotateSession(subject, oldId);
        String newId = String.valueOf(subject.getSession().getId());
        assertFalse(oldId.equals(newId), "session id must change after authentication");
        assertEquals("admin", subject.getSession().getAttribute("user"));
        ThreadContext.remove();
    }

    private static DefaultSecurityManager securityManager() {
        SimpleAccountRealm realm = new SimpleAccountRealm("test");
        realm.addAccount("admin", "secret", "admin");
        return new DefaultSecurityManager(realm);
    }

    private static String login(DefaultSecurityManager manager) {
        Subject subject = new Subject.Builder(manager).buildSubject();
        subject.login(new UsernamePasswordToken("admin", "secret"));
        String id = String.valueOf(subject.getSession().getId());
        ThreadContext.remove();
        return id;
    }

    private static Map<String, String> cookies(String sessionId) {
        return Collections.singletonMap("TENONSESSIONID", sessionId);
    }

    private static Request request(String method, String path, Map<String, String> cookies) {
        return (Request) Proxy.newProxyInstance(Request.class.getClassLoader(),
                new Class<?>[]{Request.class}, (proxy, m, args) -> switch (m.getName()) {
                    case "method" -> method;
                    case "path" -> path;
                    case "cookies" -> cookies;
                    case "realIp" -> "127.0.0.1";
                    default -> null;
                });
    }

    private static Context context(String method, String path,
                                   Map<String, String> cookies, Response response) {
        Request request = request(method, path, cookies);
        return new Context() {
            @Override
            public Request request() {
                return request;
            }

            @Override
            public Response response() {
                return response;
            }
        };
    }

    private static final class CapturingResponse implements Response {
        private int status = 200;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private Object body;

        @Override
        public int status() {
            return status;
        }

        @Override
        public void status(int status) {
            this.status = status;
        }

        @Override
        public String header(String name) {
            return headers.get(name);
        }

        @Override
        public void header(String name, String value) {
            headers.put(name, value);
        }

        @Override
        public Map<String, String> headers() {
            return headers;
        }

        @Override
        public void body(Object body) {
            this.body = body;
        }

        @Override
        public Object body() {
            return body;
        }

        @Override
        public boolean hasBody() {
            return body != null;
        }

        @Override
        public void redirect(String location) {
            this.status = 302;
            this.headers.put("Location", location);
        }
    }
}
