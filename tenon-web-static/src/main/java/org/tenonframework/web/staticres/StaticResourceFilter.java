package org.tenonframework.web.staticres;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.route.PathMatcher;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Request filter that serves static resources before route matching.
 *
 * <p>When a request path falls under {@code web.static.path-pattern} and a matching file exists in
 * one of the configured {@code locations}, the file is written as a raw byte response and the
 * request is short-circuited. Otherwise the filter continues so controller routes and other
 * filters remain unaffected. Only {@code GET} and {@code HEAD} requests are served.</p>
 *
 * <p>The configuration is resolved eagerly: an explicit {@link StaticConfiguration} {@code @Bean}
 * in the container takes precedence; otherwise settings come from {@code web.static} in
 * {@code config.yml}.</p>
 *
 * @author Tang
 */
public final class StaticResourceFilter implements RequestFilter {

    private static final Log LOG = LogFactory.getLog(StaticResourceFilter.class);
    private static final int BUFFER_SIZE = 8192;

    private final StaticConfiguration configuration;
    private final List<ResourceLocation> locations;

    /**
     * Creates the filter, resolving its configuration from the container or {@code config.yml}.
     * @param injector the injector used to discover a user-supplied {@code @Bean} configuration
     */
    @Inject
    public StaticResourceFilter(Injector injector) {
        this(resolveConfiguration(injector));
    }

    /**
     * Creates the filter with an explicit configuration. Useful for direct construction and tests.
     * @param configuration the static configuration
     */
    public StaticResourceFilter(StaticConfiguration configuration) {
        this.configuration = configuration == null ? new StaticConfiguration() : configuration;
        Path appDirectory = ResourceLocation.appDirectory();
        this.locations = new ArrayList<>();
        for (String location : this.configuration.getLocations()) {
            this.locations.add(ResourceLocation.parse(location, appDirectory));
        }
        LOG.info("Static resource filter enabled=" + this.configuration.isEnabled()
                + " with " + this.configuration);
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public StaticConfiguration getConfiguration() {
        return configuration;
    }

    @Override
    public boolean matches(Request request) {
        if (!configuration.isEnabled()) {
            return false;
        }
        String method = request.method();
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            return false;
        }
        return antMatch(configuration.getPathPattern(), request.path());
    }

    @Override
    public boolean filter(Context context) {
        String relative = relativePath(context.request().path(), configuration.getPathPattern());
        if (relative == null || relative.isEmpty() || containsTraversal(relative)) {
            return true;
        }
        for (ResourceLocation location : locations) {
            InputStream in = location.open(relative);
            if (in == null) {
                continue;
            }
            try (InputStream stream = in) {
                byte[] bytes = readAll(stream);
                Response response = context.response();
                response.status(200);
                response.header("Content-Type", contentType(relative));
                if (configuration.getCacheSeconds() > 0) {
                    response.header("Cache-Control", "max-age=" + configuration.getCacheSeconds());
                }
                response.body(new RawBody(bytes, contentType(relative)));
                return false; // Short-circuit: file found, no route or controller needed.
            } catch (Exception e) {
                LOG.warn("Failed to serve static resource '" + relative + "': " + e.getMessage());
                return true; // Let routing continue on read failure.
            }
        }
        return true; // No matching file; continue with route matching (eventual 404).
    }

    @Override
    public int order() {
        // Run after CORS (Integer.MIN_VALUE) so CORS headers are added to static responses,
        // but before ordinary filters and route dispatch.
        return Integer.MIN_VALUE + 100;
    }

    /**
     * Resolves the path relative to the location root by stripping the static prefix of the
     * path pattern, or returns {@code null} when the path is not under the pattern.
     */
    private static String relativePath(String path, String pattern) {
        String normalized = path == null ? "/" : path;
        String p = pattern == null ? "/**" : pattern;
        String prefix = "";
        if (!"/**".equals(p) && !"*".equals(p)) {
            if (p.endsWith("/**")) {
                prefix = p.substring(0, p.length() - 2);
            } else if (p.endsWith("/*")) {
                prefix = p.substring(0, p.length() - 1);
            } else {
                prefix = p;
            }
            while (prefix.endsWith("/")) {
                prefix = prefix.substring(0, prefix.length() - 1);
            }
            if (!prefix.isEmpty() && !normalized.equals(prefix)
                    && !normalized.startsWith(prefix + "/")) {
                return null;
            }
            normalized = normalized.substring(prefix.length());
        }
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    /**
     * Matches a path against a single Ant-style pattern, delegating to the shared
     * {@link PathMatcher#antMatch(String, String)} implementation.
     */
    private static boolean antMatch(String pattern, String path) {
        return PathMatcher.antMatch(pattern, path);
    }

    private static boolean containsTraversal(String path) {
        for (String segment : path.split("/")) {
            if ("..".equals(segment) || ".".equals(segment)) {
                return true;
            }
        }
        return path.indexOf('\\') >= 0;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * Infers a content type from the file extension.
     */
    private static String contentType(String path) {
        String name = path.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1) : "";
        String type;
        switch (ext) {
            case "html":
            case "htm":
                type = "text/html";
                break;
            case "css":
                type = "text/css";
                break;
            case "js":
            case "mjs":
                type = "application/javascript";
                break;
            case "json":
                type = "application/json";
                break;
            case "svg":
                type = "image/svg+xml";
                break;
            case "png":
            case "jpg":
            case "jpeg":
            case "gif":
            case "webp":
            case "ico":
                type = "image/" + ("jpg".equals(ext) ? "jpeg" : ext);
                break;
            case "txt":
            case "log":
            case "csv":
                type = "text/plain";
                break;
            case "xml":
                type = "application/xml";
                break;
            case "pdf":
                type = "application/pdf";
                break;
            case "woff":
                type = "font/woff";
                break;
            case "woff2":
                type = "font/woff2";
                break;
            case "map":
                type = "application/json";
                break;
            default:
                type = "application/octet-stream";
                break;
        }
        if (type.startsWith("text/") || "application/javascript".equals(type)
                || "application/json".equals(type) || "image/svg+xml".equals(type)) {
            return type + "; charset=UTF-8";
        }
        return type;
    }

    private static StaticConfiguration resolveConfiguration(Injector injector) {
        if (injector == null) {
            return StaticConfigLoader.load();
        }
        Binding<StaticConfiguration> binding =
                injector.getExistingBinding(Key.get(StaticConfiguration.class));
        return binding != null ? binding.getProvider().get() : StaticConfigLoader.load();
    }
}
