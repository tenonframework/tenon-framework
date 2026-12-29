package com.example.server;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HTTP tests for runtime-contributed routes ({@code Server.registerRoutes}/{@code unregisterRoutes}).
 *
 * <p>Routes are owned by an id so that a plugin can replace or remove exactly its own routes.
 * Conflicts with static routes or with other owners are rejected, and after unregister the path
 * falls back to 404.</p>
 *
 * @author Tang
 */
class DynamicRoutesHttpTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(DynamicRoutesHttpTest.class, "com.example.mvc");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void registerRouteServesAndUnregisterRemovesIt() throws Exception {
        server.server().registerRoutes("plugin-a", new GreetingController());

        assertTrue(server.get("/dynamic/hello?name=Tenon").body().contains("hello Tenon"));

        server.server().unregisterRoutes("plugin-a");

        assertEquals(404, server.get("/dynamic/hello?name=Tenon").statusCode());
        assertEquals(200, server.get("/users/1").statusCode(),
                "static routes must survive dynamic route removal");
    }

    @Test
    void replacingOwnerSwapsRoutesAtomically() throws Exception {
        server.server().registerRoutes("plugin-swap", new GreetingController());
        assertTrue(server.get("/dynamic/hello?name=first").body().contains("hello first"));

        server.server().registerRoutes("plugin-swap", new StatusController());
        assertEquals(404, server.get("/dynamic/hello?name=first").statusCode());
        assertTrue(server.get("/dynamic/status").body().contains("ready"));

        server.server().unregisterRoutes("plugin-swap");
        assertEquals(404, server.get("/dynamic/status").statusCode());
    }

    @Test
    void rejectsConflictingRoutesFromAnotherOwnerOrStaticRoute() throws Exception {
        server.server().registerRoutes("plugin-conflict", new GreetingController());
        try {
            IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                    () -> server.server().registerRoutes("plugin-other", new GreetingController()));
            assertTrue(duplicate.getMessage().contains("Route already registered"),
                    duplicate.getMessage());

            IllegalStateException staticConflict = assertThrows(IllegalStateException.class,
                    () -> server.server().registerRoutes("plugin-static", new UserRouteController()));
            assertTrue(staticConflict.getMessage().contains("Route already registered"),
                    staticConflict.getMessage());

            assertTrue(server.get("/dynamic/hello?name=kept").body().contains("hello kept"),
                    "failed registration must not disturb the existing route");
        } finally {
            server.server().unregisterRoutes("plugin-conflict");
        }
    }

    /**
     * Controller contributed by a dynamic route.
     *
     * @author Tang
     */
    @Path("/dynamic")
    public static class GreetingController {

        /**
         * Returns a greeting payload.
         * @param name the visitor name
         * @return the payload
         */
        @GET
        @Path("/hello")
        public Object hello(@QueryParam("name") String name) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", "hello " + (name == null ? "world" : name));
            return body;
        }
    }

    /**
     * Second controller used to verify owner replacement.
     *
     * @author Tang
     */
    @Path("/dynamic")
    public static class StatusController {

        /**
         * Returns a health payload.
         * @return the payload
         */
        @GET
        @Path("/status")
        public Object status() {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", "ready");
            return body;
        }
    }

    /**
     * Controller whose path collides with an existing static route.
     *
     * @author Tang
     */
    @Path("/users")
    public static class UserRouteController {

        /**
         * Collides with the static {@code GET /users/meta} route.
         * @return the payload
         */
        @GET
        @Path("/meta")
        public Object meta() {
            return Map.of("id", 1);
        }
    }
}
