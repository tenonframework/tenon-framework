package org.tenonframework.web.route;

import org.tenonframework.core.tool.StringUtils;

import java.util.HashMap;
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
        String[] segments = StringUtils.cleanPath(path).substring(1).split("/");
        if (segments.length == 1 && segments[0].isEmpty()) {
            segments = new String[0];
        }
        Map<String, String> params = new HashMap<>();
        return root.match(httpMethod, segments, 0, params);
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
