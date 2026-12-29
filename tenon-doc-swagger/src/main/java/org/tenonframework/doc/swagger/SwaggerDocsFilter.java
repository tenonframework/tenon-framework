package org.tenonframework.doc.swagger;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.name.Named;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.route.DynamicRouteRegistry;
import org.tenonframework.web.route.Route;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Request filter that serves the generated OpenAPI 3.1 document at {@code doc.swagger.path}
 * (default {@code /v3/api-docs}). The document is built from the container's registered
 * routes, including runtime-contributed routes from {@link DynamicRouteRegistry}, and cached
 * until the dynamic route revision changes.
 *
 * @author Tang
 */
public final class SwaggerDocsFilter implements RequestFilter {

    /** Guice constant name carrying the application component scan packages. */
    public static final String BASE_PACKAGES_KEY = "tenon.doc.swagger.basePackages";

    private static final Log LOG = LogFactory.getLog(SwaggerDocsFilter.class);
    private static final String JSON_CONTENT_TYPE =
            "application/vnd.oai.openapi+json;version=3.1.0; charset=UTF-8";
    private static final String YAML_CONTENT_TYPE =
            "application/vnd.oai.openapi+yaml;version=3.1.0; charset=UTF-8";

    private final Injector injector;
    private final SwaggerConfiguration config;
    private final String[] basePackages;
    private volatile byte[] cachedDocument;
    private volatile long cachedRevision = -1L;

    /**
     * Creates the filter with configuration resolved from the container and {@code config.yml}.
     * @param injector the Guice injector
     * @param basePackages comma-separated component scan packages supplied by the bootstrap
     */
    @Inject
    public SwaggerDocsFilter(Injector injector,
                             @Named(BASE_PACKAGES_KEY) String basePackages) {
        this(injector, resolveConfiguration(injector), splitPackages(basePackages));
    }

    /**
     * Creates the filter with an explicit configuration and scan packages.
     * @param injector the Guice injector used to discover routes
     * @param config the Swagger configuration
     * @param basePackages the component scan packages
     */
    public SwaggerDocsFilter(Injector injector, SwaggerConfiguration config,
                             String[] basePackages) {
        this.injector = injector;
        this.config = config == null ? new SwaggerConfiguration() : config;
        this.basePackages = basePackages == null ? new String[0] : basePackages.clone();
        LOG.info("OpenAPI 3.1 doc filter enabled=" + this.config.isEnabled()
                + " at " + this.config.getPath() + " (" + this.config.getFormat() + ")");
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public SwaggerConfiguration getConfiguration() {
        return config;
    }

    /**
     * Returns the cached or freshly generated OpenAPI document bytes.
     * @return the document bytes
     */
    public byte[] document() {
        DynamicRouteRegistry registry = dynamicRouteRegistry();
        long revision = registry == null ? 0L : registry.revision();
        byte[] cached = cachedDocument;
        if (cached != null && cachedRevision == revision) {
            return cached;
        }
        synchronized (this) {
            revision = registry == null ? 0L : registry.revision();
            if (cachedDocument == null || cachedRevision != revision) {
                List<Route> routes = new ArrayList<>(SwaggerRouteScanner.scan(injector));
                if (registry != null) {
                    routes.addAll(registry.routes());
                }
                String text = new SwaggerOpenApiGenerator(config, basePackages)
                        .generateDocument(routes);
                cachedDocument = text.getBytes(StandardCharsets.UTF_8);
                cachedRevision = revision;
            }
            return cachedDocument;
        }
    }

    @Override
    public boolean matches(Request request) {
        return config.isEnabled()
                && "GET".equalsIgnoreCase(request.method())
                && config.getPath().equals(request.path());
    }

    @Override
    public boolean filter(Context context) {
        String contentType = "yaml".equalsIgnoreCase(config.getFormat())
                ? YAML_CONTENT_TYPE : JSON_CONTENT_TYPE;
        context.response().status(200);
        context.response().body(new RawBody(document(), contentType));
        return false;
    }

    @Override
    public int order() {
        // After CORS and i18n filters, before route dispatch.
        return Integer.MIN_VALUE + 200;
    }

    private DynamicRouteRegistry dynamicRouteRegistry() {
        if (injector == null) {
            return null;
        }
        Binding<DynamicRouteRegistry> binding =
                injector.getExistingBinding(Key.get(DynamicRouteRegistry.class));
        return binding == null ? null : binding.getProvider().get();
    }

    private static SwaggerConfiguration resolveConfiguration(Injector injector) {
        if (injector == null) {
            return SwaggerConfigLoader.load();
        }
        Binding<SwaggerConfiguration> binding =
                injector.getExistingBinding(Key.get(SwaggerConfiguration.class));
        return binding != null ? binding.getProvider().get() : SwaggerConfigLoader.load();
    }

    private static String[] splitPackages(String value) {
        if (value == null || value.trim().isEmpty()) {
            return new String[0];
        }
        String[] parts = value.split(",");
        String[] result = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = parts[i].trim();
        }
        return result;
    }
}
