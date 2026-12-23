package com.example.web.shiro;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that the YAML-driven Shiro integration enforces filter chains over the real Netty
 * pipeline, keeps a native session across requests through a cookie and exposes the subject
 * to controller code.
 *
 * @author Tang
 */
@TenonTest
class ShiroHttpTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(ShiroHttpTest.class, "com.example.web.shiro");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void anonymousChainAllowsGuests() throws Exception {
        HttpResponse<String> response = server.get("/shiro/public");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("public"), response.body());
    }

    @Test
    void authcChainRejectsGuests() throws Exception {
        HttpResponse<String> response = server.get("/shiro/secure");
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("unauthenticated"), response.body());
    }

    @Test
    void invalidCredentialsAreRejected() throws Exception {
        assertEquals(401, server.postJson("/shiro/login", credentials("admin", "wrong")).statusCode());
        assertEquals(401, server.postJson("/shiro/login", credentials("ghost", "secret")).statusCode());
    }

    @Test
    void loginIssuesCookieAndSubjectIsVisible() throws Exception {
        String cookie = login("admin", "admin123");
        HttpResponse<String> response = getWithCookie("/shiro/secure", cookie);
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("admin"), response.body());
    }

    @Test
    void roleRuleRestrictsAdminPath() throws Exception {
        assertEquals(403, getWithCookie("/shiro/admin", login("alice", "secret")).statusCode());
        assertEquals(200, getWithCookie("/shiro/admin", login("admin", "admin123")).statusCode());
    }

    @Test
    void permissionRuleUsesRoleAndWildcardPermissions() throws Exception {
        assertEquals(403, getWithCookie("/shiro/perms", login("bob", "bob123")).statusCode());
        assertEquals(200, getWithCookie("/shiro/perms", login("alice", "secret")).statusCode());
        assertEquals(200, getWithCookie("/shiro/perms", login("admin", "admin123")).statusCode());
    }

    @Test
    void logoutStopsTheNativeSession() throws Exception {
        String cookie = login("admin", "admin123");
        HttpResponse<String> logout = getWithCookie("/shiro/logout", cookie);
        assertEquals(200, logout.statusCode());
        String expired = header(logout, "Set-Cookie");
        assertNotNull(expired);
        assertTrue(expired.contains("Max-Age=0"), expired);
        assertEquals(401, getWithCookie("/shiro/secure", cookie).statusCode());
    }

    @Test
    void unknownSessionIdIsTreatedAsGuest() throws Exception {
        HttpResponse<String> response = getWithCookie("/shiro/secure", "TENONSESSIONID=not-a-session");
        assertEquals(401, response.statusCode());
    }

    private static String login(String username, String password) throws Exception {
        HttpResponse<String> response = server.postJson("/shiro/login", credentials(username, password));
        assertEquals(200, response.statusCode(), response.body());
        String setCookie = header(response, "Set-Cookie");
        assertNotNull(setCookie, "login must issue a session cookie");
        assertTrue(setCookie.startsWith("TENONSESSIONID="), setCookie);
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private static HttpResponse<String> getWithCookie(String path, String cookie) throws Exception {
        return server.get(path, Collections.singletonMap("Cookie", cookie));
    }

    private static String credentials(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private static String header(HttpResponse<String> response, String name) {
        return response.headers().firstValue(name).orElse(null);
    }
}
