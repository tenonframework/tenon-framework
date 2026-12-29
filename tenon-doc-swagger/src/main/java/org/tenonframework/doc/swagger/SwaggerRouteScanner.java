package org.tenonframework.doc.swagger;

import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import org.tenonframework.core.tool.StringUtils;
import org.tenonframework.web.route.Route;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Collects the same JAX-RS routes registered by {@code ResourceScanner} directly from the
 * Guice injector, so the documentation filter does not depend on the running server.
 *
 * @author Tang
 */
public final class SwaggerRouteScanner {

    private SwaggerRouteScanner() {
    }

    /**
     * Scans all container-managed beans for JAX-RS resource routes.
     * @param injector the Guice injector
     * @return the discovered routes
     */
    public static List<Route> scan(Injector injector) {
        List<Route> routes = new ArrayList<>();
        if (injector == null) {
            return routes;
        }
        for (Binding<?> binding : injector.getAllBindings().values()) {
            Key<?> key = binding.getKey();
            if (key.getAnnotation() instanceof com.google.inject.name.Named) {
                continue;
            }
            Object bean = injector.getInstance(key);
            if (bean == null) {
                continue;
            }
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
                routes.add(new Route(verb, fullPath, bean, method, segments));
            }
        }
        return routes;
    }

    private static Class<?> resolveResourceClass(Class<?> type) {
        for (Class<?> current = type;
             current != null && current != Object.class;
             current = current.getSuperclass()) {
            if (current.isAnnotationPresent(Path.class)) {
                return current;
            }
        }
        return null;
    }

    private static String resolveVerb(Method method) {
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
