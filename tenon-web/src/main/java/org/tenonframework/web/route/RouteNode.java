package org.tenonframework.web.route;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Radix-tree node holding static children, one parameter child, and verb-to-route bindings.
 *
 * @author Tang
 */
public final class RouteNode {

    final Map<String, RouteNode> staticChildren = new HashMap<>();
    RouteNode paramChild;
    String paramName;
    final Map<String, Route> httpMethods = new HashMap<>();

    /**
     * Matches an HTTP method and path against registered routes.
     * @param httpMethod the httpMethod
     * @param segments the segments
     * @param index the index
     * @param pathParams the pathParams
     * @return the result
     */
    RouteMatch match(String httpMethod, String[] segments, int index,
                     Map<String, String> pathParams) {
        if (index == segments.length) {
            Route route = httpMethods.get(httpMethod);
            return route == null ? null
                    : new RouteMatch(route, pathParams.isEmpty() ? Collections.emptyMap() : pathParams);
        }
        String segment = segments[index];
        RouteNode next = staticChildren.get(segment);
        if (next != null) {
            return next.match(httpMethod, segments, index + 1, pathParams);
        }
        if (paramChild != null) {
            pathParams.put(paramChild.paramName, segment);
            RouteMatch match = paramChild.match(httpMethod, segments, index + 1, pathParams);
            if (match != null) {
                return match;
            }
            pathParams.remove(paramChild.paramName); // Backtrack.
        }
        return null;
    }
}
