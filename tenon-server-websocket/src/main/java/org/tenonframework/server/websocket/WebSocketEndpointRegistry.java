package org.tenonframework.server.websocket;

import jakarta.websocket.DeploymentException;
import jakarta.websocket.server.ServerContainer;
import jakarta.websocket.server.ServerEndpoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Discovers and registers JSR-356 {@link ServerEndpoint} classes with a container's
 * {@link ServerContainer}, and provides path matching for HTTP upgrade interception.
 *
 * <p>Applications declare endpoints with the standard {@code @ServerEndpoint} annotation; no
 * Tenon-specific endpoint annotation is required.</p>
 *
 * @author Tang
 */
public final class WebSocketEndpointRegistry {

    /** ServletContext attribute under which JSR-356 containers expose {@link ServerContainer}. */
    public static final String SERVER_CONTAINER_ATTRIBUTE = ServerContainer.class.getName();

    private WebSocketEndpointRegistry() {
    }

    /**
     * Filters classes annotated with {@link ServerEndpoint}, preserving discovery order.
     * @param candidates the candidate classes
     * @return the annotated endpoint classes
     */
    public static List<Class<?>> annotatedEndpoints(Collection<Class<?>> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<Class<?>> result = new ArrayList<>();
        for (Class<?> candidate : candidates) {
            if (candidate != null && candidate.isAnnotationPresent(ServerEndpoint.class)) {
                result.add(candidate);
            }
        }
        return result;
    }

    /**
     * Registers annotated endpoint classes with a JSR-356 server container.
     * @param container the container
     * @param endpoints the endpoint classes
     * @throws DeploymentException when an endpoint cannot be deployed
     */
    public static void register(ServerContainer container, Collection<Class<?>> endpoints)
            throws DeploymentException {
        if (container == null || endpoints == null || endpoints.isEmpty()) {
            return;
        }
        for (Class<?> endpoint : annotatedEndpoints(endpoints)) {
            container.addEndpoint(endpoint);
        }
    }

    /**
     * Returns the path template declared by an endpoint class.
     * @param endpoint the endpoint class
     * @return the path, or {@code null} when not annotated
     */
    public static String pathOf(Class<?> endpoint) {
        ServerEndpoint annotation = endpoint == null ? null : endpoint.getAnnotation(ServerEndpoint.class);
        return annotation == null ? null : annotation.value();
    }

    /**
     * Returns whether an inbound request is a WebSocket upgrade for one of the given endpoints.
     * @param requestPath the request path without query string
     * @param upgradeHeader the {@code Upgrade} header value
     * @param connectionHeader the {@code Connection} header value
     * @param endpoints the registered endpoint classes
     * @return {@code true} when the request should be handed to the WebSocket container
     */
    public static boolean isUpgrade(String requestPath, String upgradeHeader,
                                    String connectionHeader, Collection<Class<?>> endpoints) {
        if (requestPath == null || !"websocket".equalsIgnoreCase(trim(upgradeHeader))
                || !containsToken(connectionHeader, "Upgrade")) {
            return false;
        }
        if (endpoints == null || endpoints.isEmpty()) {
            return false;
        }
        for (Class<?> endpoint : annotatedEndpoints(endpoints)) {
            Pattern pattern = pathPattern(pathOf(endpoint));
            if (pattern != null && pattern.matcher(requestPath).matches()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Compiles a JSR-356 endpoint path template (for example {@code /ws/{id}}) into a regex.
     * @param template the path template
     * @return the compiled pattern, or {@code null} when the template is invalid
     */
    public static Pattern pathPattern(String template) {
        if (template == null || template.isEmpty()) {
            return null;
        }
        String normalized = template.startsWith("/") ? template : "/" + template;
        StringBuilder regex = new StringBuilder();
        int i = 0;
        while (i < normalized.length()) {
            int open = normalized.indexOf('{', i);
            if (open < 0) {
                regex.append(Pattern.quote(normalized.substring(i)));
                break;
            }
            regex.append(Pattern.quote(normalized.substring(i, open)));
            int close = normalized.indexOf('}', open + 1);
            if (close < 0) {
                return null;
            }
            regex.append("[^/]+");
            i = close + 1;
        }
        return Pattern.compile(regex.toString());
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean containsToken(String header, String token) {
        if (header == null) {
            return false;
        }
        for (String part : header.split(",")) {
            if (token.equalsIgnoreCase(part.trim())) {
                return true;
            }
        }
        return false;
    }
}
