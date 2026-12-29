package org.tenonframework.doc.swagger.ui;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.MimeTypes;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.filter.RequestFilter;

import java.io.IOException;
import java.io.InputStream;

/**
 * Request filter that serves the embedded Swagger UI from the WebJar at {@code doc.swagger-ui.path}
 * (default {@code /swagger-ui}). The {@code swagger-initializer.js} script is generated dynamically
 * so the UI always points at {@code doc.swagger.path} without any manual configuration.
 *
 * <p>Only {@code GET} and {@code HEAD} requests are handled; unknown files under the UI path
 * return 404 rather than falling through to application routes.</p>
 *
 * @author Tang
 */
public final class SwaggerUiFilter implements RequestFilter {

    private static final Log LOG = LogFactory.getLog(SwaggerUiFilter.class);
    private static final String HTML_CONTENT_TYPE = "text/html; charset=UTF-8";
    private static final String JS_CONTENT_TYPE = "application/javascript; charset=UTF-8";
    private static final String INITIALIZER = "swagger-initializer.js";
    private static final String INDEX = "index.html";

    private final SwaggerUiConfiguration config;
    private final SwaggerUiAssets assets;

    /**
     * Creates the filter, resolving {@link SwaggerUiConfiguration} from the container or
     * {@code config.yml}.
     * @param injector the Guice injector
     */
    @Inject
    public SwaggerUiFilter(Injector injector) {
        this(resolveConfiguration(injector), new SwaggerUiAssets());
    }

    /**
     * Creates the filter with explicit configuration and assets.
     * @param config the UI configuration
     * @param assets the WebJar resource accessor
     */
    public SwaggerUiFilter(SwaggerUiConfiguration config, SwaggerUiAssets assets) {
        this.config = config == null ? new SwaggerUiConfiguration() : config;
        this.assets = assets == null ? new SwaggerUiAssets() : assets;
        LOG.info("Embedded Swagger UI enabled=" + this.config.isEnabled()
                + " at " + this.config.getPath() + " -> " + this.config.getDocPath());
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public SwaggerUiConfiguration getConfiguration() {
        return config;
    }

    @Override
    public boolean matches(Request request) {
        if (!config.isEnabled()) {
            return false;
        }
        String method = request.method();
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            return false;
        }
        String path = request.path();
        String prefix = config.getPath();
        return path != null && (path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    @Override
    public boolean filter(Context context) {
        String path = context.request().path();
        String prefix = config.getPath();
        String relative = path.equals(prefix) ? "" : path.substring(prefix.length() + 1);

        try {
            if (relative.isEmpty() || INDEX.equals(relative)) {
                byte[] html = assets.indexHtml(prefix, config.getTitle());
                if (html != null) {
                    write(context.response(), HTML_CONTENT_TYPE, html, "no-cache");
                    return false;
                }
            } else if (INITIALIZER.equals(relative)) {
                write(context.response(), JS_CONTENT_TYPE,
                        SwaggerUiInitializer.render(config), "no-cache");
                return false;
            } else {
                byte[] bytes = readAsset(relative);
                if (bytes != null) {
                    String cache = config.getCacheSeconds() > 0
                            ? "max-age=" + config.getCacheSeconds() : "no-cache";
                    write(context.response(), MimeTypes.guess(relative), bytes, cache);
                    return false;
                }
            }
        } catch (IllegalArgumentException e) {
            LOG.warn("Rejected Swagger UI request '" + path + "': " + e.getMessage());
        } catch (IOException e) {
            LOG.warn("Failed to serve Swagger UI resource '" + path + "': " + e.getMessage());
        }
        context.response().status(404);
        context.response().body(new RawBody(new byte[0], "text/plain; charset=UTF-8"));
        return false;
    }

    @Override
    public int order() {
        // After CORS (MIN_VALUE) and static resources (+100), before OpenAPI docs (+200).
        return Integer.MIN_VALUE + 150;
    }

    private static void write(Response response, String contentType, byte[] bytes, String cache) {
        response.status(200);
        response.header("Content-Type", contentType);
        response.header("Cache-Control", cache);
        response.header("X-Content-Type-Options", "nosniff");
        response.body(new RawBody(bytes, contentType));
    }

    private byte[] readAsset(String relative) throws IOException {
        if (!SwaggerUiAssets.safeRelativePath(relative)) {
            return null;
        }
        try (InputStream in = assets.open(relative)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    private static SwaggerUiConfiguration resolveConfiguration(Injector injector) {
        if (injector == null) {
            return SwaggerUiConfigLoader.load();
        }
        Binding<SwaggerUiConfiguration> binding =
                injector.getExistingBinding(Key.get(SwaggerUiConfiguration.class));
        return binding != null ? binding.getProvider().get() : SwaggerUiConfigLoader.load();
    }
}
