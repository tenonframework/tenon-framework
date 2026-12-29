package org.tenonframework.web.route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe snapshot registry of routes contributed at runtime, for example by dynamically
 * loaded plugins.
 *
 * <p>The application binds one instance and shares it between the HTTP server (which routes
 * requests and updates the registry) and optional route consumers such as OpenAPI generation
 * (which reads {@link #routes()} and watches {@link #revision()} for changes).</p>
 *
 * @author Tang
 */
public final class DynamicRouteRegistry {

    private final AtomicLong revision = new AtomicLong();
    private volatile List<Route> routes = Collections.emptyList();

    /**
     * Returns the currently registered dynamic routes.
     * @return an immutable snapshot, never {@code null}
     */
    public List<Route> routes() {
        return routes;
    }

    /**
     * Returns a monotonically increasing revision that changes whenever the route snapshot is
     * updated.
     * @return the revision
     */
    public long revision() {
        return revision.get();
    }

    /**
     * Replaces the dynamic route snapshot and increments the revision.
     * @param routes the new dynamic routes
     */
    public void update(List<Route> routes) {
        List<Route> copy = routes == null || routes.isEmpty()
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(routes));
        this.routes = copy;
        revision.incrementAndGet();
    }

    /**
     * Clears all dynamic routes.
     */
    public void clear() {
        update(Collections.emptyList());
    }
}
