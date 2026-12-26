package org.tenonframework.web.route;

import org.tenonframework.core.tool.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Radix-tree router that matches HTTP methods and paths to registered routes.
 *
 * @author Tang
 */
public final class RouteTrie {

    private final RouteNode root = new RouteNode();

    /**
     * Inserts a route into the trie.
     * @param route the route
     */
    public void insert(Route route) {
        String[] segments = route.getSegments();
        RouteNode node = root;
        for (String segment : segments) {
            if (isParam(segment)) {
                if (node.paramChild == null) {
                    node.paramChild = new RouteNode();
                    node.paramChild.paramName = segment.substring(1, segment.length() - 1);
                }
                node = node.paramChild;
            } else {
                node = node.staticChildren.computeIfAbsent(segment, k -> new RouteNode());
            }
        }
        node.httpMethods.put(route.getHttpMethod(), route);
    }

    /**
     * Matches an HTTP method and path against registered routes.
     * @param httpMethod the httpMethod
     * @param path the path
     * @return the result
     */
    public RouteMatch match(String httpMethod, String path) {
        // Fast path for the common normalized URI: walk segments directly instead of
        // cleanPath() + substring() + split() + an eager HashMap for path parameters.
        if (path != null && !path.isEmpty() && path.charAt(0) == '/' && path.indexOf("//") < 0) {
            return matchNormalized(httpMethod, path);
        }
        String[] segments = StringUtils.cleanPath(path).substring(1).split("/");
        if (segments.length == 1 && segments[0].isEmpty()) {
            segments = new String[0];
        }
        Map<String, String> params = new HashMap<>();
        return root.match(httpMethod, segments, 0, params);
    }

    /**
     * Returns every registered route, used at startup to precompile controllers and interceptors.
     * @return all routes
     */
    public List<Route> allRoutes() {
        List<Route> routes = new ArrayList<>();
        collect(root, routes);
        return routes;
    }

    private static void collect(RouteNode node, List<Route> routes) {
        routes.addAll(node.httpMethods.values());
        for (RouteNode child : node.staticChildren.values()) {
            collect(child, routes);
        }
        if (node.paramChild != null) {
            collect(node.paramChild, routes);
        }
    }

    private RouteMatch matchNormalized(String httpMethod, String path) {
        return matchNode(root, httpMethod, path, 1, null);
    }

    private static RouteMatch matchNode(RouteNode node, String httpMethod, String path,
                                        int start, Map<String, String> params) {
        int len = path.length();
        if (start >= len) {
            Route route = node.httpMethods.get(httpMethod);
            return route == null ? null
                    : new RouteMatch(route, params == null ? Collections.emptyMap() : params);
        }
        int slash = path.indexOf('/', start);
        int end = slash < 0 ? len : slash;
        String segment = path.substring(start, end);
        int next = slash < 0 ? len : slash + 1;
        RouteNode staticChild = node.staticChildren.get(segment);
        if (staticChild != null) {
            return matchNode(staticChild, httpMethod, path, next, params);
        }
        if (node.paramChild != null) {
            if (params == null) {
                params = new HashMap<>();
            }
            params.put(node.paramChild.paramName, segment);
            RouteMatch match = matchNode(node.paramChild, httpMethod, path, next, params);
            if (match != null) {
                return match;
            }
            params.remove(node.paramChild.paramName); // Backtrack.
        }
        return null;
    }

    /**
     * Checks whether a path segment is a parameter placeholder.
     * @param segment the segment
     * @return the result
     */
    private boolean isParam(String segment) {
        return segment.length() >= 2 && segment.startsWith("{") && segment.endsWith("}");
    }
}
