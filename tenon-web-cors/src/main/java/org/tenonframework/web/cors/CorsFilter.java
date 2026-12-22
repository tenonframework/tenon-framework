package org.tenonframework.web.cors;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.filter.RequestFilter;

import java.util.Locale;
import java.util.Set;

/**
 * Request filter that applies cross-origin resource sharing headers.
 *
 * <p>The configuration is resolved eagerly: an explicit {@link CorsConfiguration} {@code @Bean}
 * in the container takes precedence; otherwise the settings come from {@code web.cors} in
 * {@code config.yml}. The filter short-circuits CORS preflight requests with a {@code 204}
 * response and adds CORS headers to every matching request.</p>
 *
 * @author Tang
 */
public final class CorsFilter implements RequestFilter {

    private static final Log LOG = LogFactory.getLog(CorsFilter.class);

    private static final String ORIGIN = "Origin";
    private static final String ACCESS_CONTROL_REQUEST_METHOD = "Access-Control-Request-Method";
    private static final String ACCESS_CONTROL_ALLOW_ORIGIN = "Access-Control-Allow-Origin";
    private static final String ACCESS_CONTROL_ALLOW_METHODS = "Access-Control-Allow-Methods";
    private static final String ACCESS_CONTROL_ALLOW_HEADERS = "Access-Control-Allow-Headers";
    private static final String ACCESS_CONTROL_EXPOSE_HEADERS = "Access-Control-Expose-Headers";
    private static final String ACCESS_CONTROL_ALLOW_CREDENTIALS = "Access-Control-Allow-Credentials";
    private static final String ACCESS_CONTROL_MAX_AGE = "Access-Control-Max-Age";
    private static final String VARY = "Vary";

    private final CorsConfiguration configuration;

    /**
     * Creates the filter, resolving its configuration from the container or {@code config.yml}.
     * @param injector the injector used to discover a user-supplied {@code @Bean} configuration
     */
    @Inject
    public CorsFilter(Injector injector) {
        Binding<CorsConfiguration> binding =
                injector.getExistingBinding(Key.get(CorsConfiguration.class));
        this.configuration = binding != null
                ? binding.getProvider().get()
                : CorsConfigLoader.load();
        LOG.info("CORS filter enabled=" + configuration.isEnabled() + " with " + configuration);
    }

    /**
     * Creates the filter with an explicit configuration. Useful for direct construction and tests.
     * @param configuration the CORS configuration
     */
    public CorsFilter(CorsConfiguration configuration) {
        this.configuration = configuration == null ? new CorsConfiguration() : configuration;
    }

    /**
     * Returns the resolved configuration.
     * @return the configuration
     */
    public CorsConfiguration getConfiguration() {
        return configuration;
    }

    @Override
    public boolean matches(Request request) {
        return configuration.isEnabled() && pathMatches(request.path());
    }

    @Override
    public boolean filter(Context context) {
        Request request = context.request();
        Response response = context.response();
        String origin = request.header(ORIGIN);
        if (origin == null || origin.trim().isEmpty()) {
            return true; // Not a cross-origin request.
        }

        String allowOrigin = resolveAllowOrigin(origin);
        if (allowOrigin == null) {
            return true; // Origin not permitted; leave response untouched.
        }

        response.header(ACCESS_CONTROL_ALLOW_ORIGIN, allowOrigin);
        if (!"*".equals(allowOrigin) || configuration.isAllowCredentials()) {
            addVaryOrigin(response);
        }
        if (configuration.isAllowCredentials()) {
            response.header(ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
        }

        boolean preflight = "OPTIONS".equalsIgnoreCase(request.method())
                && request.header(ACCESS_CONTROL_REQUEST_METHOD) != null;
        if (preflight) {
            response.header(ACCESS_CONTROL_ALLOW_METHODS, join(configuration.getAllowedMethods()));
            response.header(ACCESS_CONTROL_ALLOW_HEADERS, join(configuration.getAllowedHeaders()));
            if (configuration.getMaxAge() > 0) {
                response.header(ACCESS_CONTROL_MAX_AGE, String.valueOf(configuration.getMaxAge()));
            }
            response.status(204);
            return false; // Short-circuit: no route or controller needed for preflight.
        }

        if (!configuration.getExposedHeaders().isEmpty()) {
            response.header(ACCESS_CONTROL_EXPOSE_HEADERS, join(configuration.getExposedHeaders()));
        }
        return true; // Continue normal routing for the actual request.
    }

    @Override
    public int order() {
        return Integer.MIN_VALUE; // Run before all other filters and interceptors.
    }

    /**
     * Resolves the value for the Access-Control-Allow-Origin header.
     * @param origin the request Origin value
     * @return the header value, or {@code null} when the origin is not allowed
     */
    private String resolveAllowOrigin(String origin) {
        Set<String> allowed = configuration.getAllowedOrigins();
        if (allowed.contains("*")) {
            // Browsers reject "*" together with credentials; echo the concrete origin instead.
            return configuration.isAllowCredentials() ? origin : "*";
        }
        for (String candidate : allowed) {
            if (candidate.equalsIgnoreCase(origin)) {
                return origin;
            }
            if (candidate.endsWith("/*") && origin.startsWith(candidate.substring(0, candidate.length() - 1))) {
                return origin;
            }
        }
        return null;
    }

    /**
     * Adds or extends the Vary header with Origin.
     * @param response the response
     */
    private void addVaryOrigin(Response response) {
        String vary = response.header(VARY);
        if (vary == null || vary.isEmpty()) {
            response.header(VARY, "Origin");
        } else if (!vary.toLowerCase(Locale.ROOT).contains("origin")) {
            response.header(VARY, vary + ", Origin");
        }
    }

    /**
     * Checks whether the request path matches any configured pattern.
     * @param path the request path
     * @return the result
     */
    private boolean pathMatches(String path) {
        String normalized = path == null ? "/" : path;
        for (String pattern : configuration.getPathPatterns()) {
            if (antMatch(pattern, normalized)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Matches a path against a simple Ant-style pattern supporting {@code **} and {@code *}.
     * @param pattern the pattern
     * @param path the path
     * @return the result
     */
    public static boolean antMatch(String pattern, String path) {
        if (pattern == null || path == null) {
            return false;
        }
        if ("/**".equals(pattern) || "*".equals(pattern)) {
            return true;
        }
        if (pattern.equals(path)) {
            return true;
        }
        if (pattern.endsWith("/**")) {
            String prefix = pattern.substring(0, pattern.length() - 2);
            while (prefix.endsWith("/")) {
                prefix = prefix.substring(0, prefix.length() - 1);
            }
            return path.equals(prefix) || path.startsWith(prefix + "/");
        }
        if (pattern.endsWith("/*")) {
            String prefix = pattern.substring(0, pattern.length() - 1);
            if (!path.startsWith(prefix)) {
                return false;
            }
            String tail = path.substring(prefix.length());
            return !tail.contains("/");
        }
        return false;
    }

    /**
     * Joins a set of values into a comma-separated header value.
     * @param values the values
     * @return the joined value
     */
    private static String join(Set<String> values) {
        return String.join(", ", values);
    }
}
