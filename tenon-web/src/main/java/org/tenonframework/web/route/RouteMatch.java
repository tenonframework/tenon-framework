package org.tenonframework.web.route;

import java.util.Map;

/**
 * Result of a successful route match, containing the route and extracted path parameters.
 *
 * @author Tang
 */
public final class RouteMatch {

    private final Route route;
    private final Map<String, String> pathParams;

    /**
     * Creates a new RouteMatch.
     * @param route the route
     * @param pathParams the pathParams
     */
    public RouteMatch(Route route, Map<String, String> pathParams) {
        this.route = route;
        this.pathParams = pathParams;
    }

    /**
     * Returns the matched route.
     * @return the result
     */
    public Route getRoute() {
        return route;
    }

    public Map<String, String> getPathParams() {
        return pathParams;
    }
}
