package org.tenonframework.doc.swagger;

import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.web.route.ResourceScanner;
import org.tenonframework.web.route.Route;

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
            routes.addAll(ResourceScanner.scanController(bean));
        }
        return routes;
    }
}
