package org.tenonframework.server;

import org.tenonframework.web.adapt.ArgumentResolver;
import org.tenonframework.web.adapt.CompiledRoute;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.Route;
import org.tenonframework.web.route.RouteMatch;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.web.validation.ArgumentValidator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Owner-partitioned dynamic route table used by {@link RequestDispatcher} for routes registered
 * at runtime, for example by plugins.
 *
 * <p>Updates rebuild an immutable snapshot (route trie, compiled routes) published through a
 * volatile field, so request threads match dynamic routes without locking.</p>
 *
 * @author Tang
 */
final class DynamicRoutes {

    private final Supplier<Set<String>> staticRouteKeys;
    private final Object lock = new Object();
    private final Map<String, List<Route>> ownerRoutes = new LinkedHashMap<>();
    private ArgumentResolver resolver;
    private ArgumentValidator validator;
    private Interceptor[] staticInterceptors = new Interceptor[0];
    private Interceptor[] dynamicInterceptors = new Interceptor[0];
    private volatile Snapshot snapshot = new Snapshot(new RouteTrie(),
            Collections.emptyMap(), Collections.emptyList());

    DynamicRoutes(Supplier<Set<String>> staticRouteKeys) {
        this.staticRouteKeys = staticRouteKeys;
    }

    void activate(ArgumentResolver resolver, ArgumentValidator validator,
                  Interceptor[] staticInterceptors, Interceptor[] dynamicInterceptors) {
        synchronized (lock) {
            this.resolver = resolver;
            this.validator = validator;
            this.staticInterceptors = staticInterceptors == null
                    ? new Interceptor[0] : staticInterceptors;
            this.dynamicInterceptors = dynamicInterceptors == null
                    ? new Interceptor[0] : dynamicInterceptors;
            rebuildLocked();
        }
    }

    void replaceOwner(String owner, List<Route> routes) {
        synchronized (lock) {
            Set<String> keys = new HashSet<>(staticRouteKeys.get());
            for (Map.Entry<String, List<Route>> entry : ownerRoutes.entrySet()) {
                if (entry.getKey().equals(owner)) {
                    continue;
                }
                for (Route route : entry.getValue()) {
                    keys.add(routeKey(route));
                }
            }
            for (Route route : routes) {
                String key = routeKey(route);
                if (!keys.add(key)) {
                    throw new IllegalStateException("Route already registered: " + key);
                }
            }
            ownerRoutes.put(owner, new ArrayList<>(routes));
            rebuildLocked();
        }
    }

    void removeOwner(String owner) {
        synchronized (lock) {
            if (ownerRoutes.remove(owner) != null) {
                rebuildLocked();
            }
        }
    }

    RouteMatch match(String method, String path) {
        return snapshot.trie.match(method, path);
    }

    CompiledRoute compiled(Route route) {
        return snapshot.compiled.get(route);
    }

    List<Route> allRoutes() {
        return snapshot.routes;
    }

    private void rebuildLocked() {
        RouteTrie trie = new RouteTrie();
        Map<Route, CompiledRoute> compiled = new IdentityHashMap<>();
        List<Route> all = new ArrayList<>();
        for (List<Route> routes : ownerRoutes.values()) {
            for (Route route : routes) {
                trie.insert(route);
                all.add(route);
                if (resolver != null) {
                    compiled.put(route, new CompiledRoute(route, resolver, validator,
                            staticInterceptors, dynamicInterceptors));
                }
            }
        }
        snapshot = new Snapshot(trie, compiled, Collections.unmodifiableList(all));
    }

    private static String routeKey(Route route) {
        return route.getHttpMethod() + " " + route.getPath();
    }

    private static final class Snapshot {

        private final RouteTrie trie;
        private final Map<Route, CompiledRoute> compiled;
        private final List<Route> routes;

        private Snapshot(RouteTrie trie, Map<Route, CompiledRoute> compiled, List<Route> routes) {
            this.trie = trie;
            this.compiled = compiled;
            this.routes = routes;
        }
    }
}
