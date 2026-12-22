package org.tenonframework.web.route;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.StringUtils;
import org.tenonframework.context.AppContext;

import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import java.lang.reflect.Method;

/**
 * Scans container-managed controllers and builds the route trie from JAX-RS annotations.
 *
 * @author Tang
 */
public final class ResourceScanner {

    private static final Log LOG = LogFactory.getLog(ResourceScanner.class);

    private final AppContext appContext;

    /**
     * Creates a new ResourceScanner.
     * @param appContext the appContext
     */
    public ResourceScanner(AppContext appContext) {
        this.appContext = appContext;
    }

    /**
     * Builds a route trie from all container-managed controllers.
     * @return the result
     */
    public RouteTrie buildRoutes() {
        RouteTrie trie = new RouteTrie();
        // Scan container-managed beans annotated with JAX-RS @Path.
        for (Object bean : appContext.getBeansOfType(Object.class)) {
            Class<?> clazz = resolveResourceClass(bean.getClass());
            if (clazz == null) {
                continue;
            }
            String root = clazz.getAnnotation(Path.class).value();
            for (Method method : clazz.getDeclaredMethods()) {
                String verb = resolveVerb(method);
                if (verb == null) {
                    continue;
                }
                String sub = method.isAnnotationPresent(Path.class)
                        ? method.getAnnotation(Path.class).value() : "";
                String fullPath = StringUtils.cleanPath(root + "/" + sub);
                String[] segments = fullPath.substring(1).split("/");
                Route route = new Route(verb, fullPath, bean, method, segments);
                trie.insert(route);
                LOG.debug("Route registered: " + verb + " " + fullPath);
            }
        }
        return trie;
    }

    /**
     * Finds the original resource class in the hierarchy. Guice AOP may return a generated
     * subclass proxy that does not inherit the non-inherited {@code @Path} annotation.
     * @param type the runtime bean class
     * @return the resource class, or {@code null} when no {@code @Path} is present
     */
    private Class<?> resolveResourceClass(Class<?> type) {
        for (Class<?> current = type;
             current != null && current != Object.class;
             current = current.getSuperclass()) {
            if (current.isAnnotationPresent(Path.class)) {
                return current;
            }
        }
        return null;
    }

    /**
     * Resolves the HTTP verb from JAX-RS method annotations.
     * @param method the method
     * @return the result
     */
    private String resolveVerb(Method method) {
        if (method.isAnnotationPresent(GET.class)) {
            return "GET";
        }
        if (method.isAnnotationPresent(POST.class)) {
            return "POST";
        }
        if (method.isAnnotationPresent(PUT.class)) {
            return "PUT";
        }
        if (method.isAnnotationPresent(DELETE.class)) {
            return "DELETE";
        }
        return null;
    }
}
