package org.tenonframework.web.cors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Cross-origin resource sharing settings.
 *
 * <p>An instance can be declared as a {@code @Bean} for programmatic configuration, or created
 * by {@link CorsConfigLoader} from the {@code web.cors} section of {@code config.yml}. Defaults
 * follow the common CORS convention: all origins and headers are allowed, the standard HTTP
 * methods are permitted, credentials are disabled and the preflight cache lasts 1800 seconds.</p>
 *
 * <p>Enabling {@code allowCredentials} requires an explicit {@code allowedOrigins} allowlist;
 * wildcard origins are rejected by {@link #validate()} and by {@link CorsFilter} at startup.</p>
 *
 * @author Tang
 */
public final class CorsConfiguration {

    /** Default allowed methods. */
    public static final List<String> DEFAULT_METHODS =
            Collections.unmodifiableList(Arrays.asList("GET", "POST", "PUT", "DELETE", "HEAD", "OPTIONS", "PATCH"));

    private boolean enabled = true;
    private final Set<String> allowedOrigins = new LinkedHashSet<>();
    private final Set<String> allowedMethods = new LinkedHashSet<>();
    private final Set<String> allowedHeaders = new LinkedHashSet<>();
    private final Set<String> exposedHeaders = new LinkedHashSet<>();
    private boolean allowCredentials;
    private long maxAge = 1800L;
    private final List<String> pathPatterns = new ArrayList<>();

    /**
     * Creates a configuration with conventional defaults.
     */
    public CorsConfiguration() {
        allowedOrigins.add("*");
        allowedMethods.addAll(DEFAULT_METHODS);
        allowedHeaders.add("*");
        pathPatterns.add("/**");
    }

    /**
     * Returns whether CORS handling is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables CORS handling.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public CorsConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the allowed origins.
     * @return an unmodifiable view of the origins
     */
    public Set<String> getAllowedOrigins() {
        return Collections.unmodifiableSet(allowedOrigins);
    }

    /**
     * Replaces the allowed origins.
     * @param origins the origins, may contain {@code *}
     * @return this configuration
     */
    public CorsConfiguration setAllowedOrigins(String... origins) {
        return setAllowedOrigins(Arrays.asList(origins));
    }

    /**
     * Replaces the allowed origins.
     * @param origins the origins, may contain {@code *}
     * @return this configuration
     */
    public CorsConfiguration setAllowedOrigins(Iterable<String> origins) {
        replace(allowedOrigins, origins);
        validate();
        return this;
    }

    /**
     * Returns the allowed HTTP methods.
     * @return an unmodifiable view of the methods
     */
    public Set<String> getAllowedMethods() {
        return Collections.unmodifiableSet(allowedMethods);
    }

    /**
     * Replaces the allowed HTTP methods.
     * @param methods the methods
     * @return this configuration
     */
    public CorsConfiguration setAllowedMethods(String... methods) {
        return setAllowedMethods(Arrays.asList(methods));
    }

    /**
     * Replaces the allowed HTTP methods.
     * @param methods the methods
     * @return this configuration
     */
    public CorsConfiguration setAllowedMethods(Iterable<String> methods) {
        replace(allowedMethods, methods);
        return this;
    }

    /**
     * Returns the allowed request headers.
     * @return an unmodifiable view of the headers
     */
    public Set<String> getAllowedHeaders() {
        return Collections.unmodifiableSet(allowedHeaders);
    }

    /**
     * Replaces the allowed request headers.
     * @param headers the headers, may contain {@code *}
     * @return this configuration
     */
    public CorsConfiguration setAllowedHeaders(String... headers) {
        return setAllowedHeaders(Arrays.asList(headers));
    }

    /**
     * Replaces the allowed request headers.
     * @param headers the headers, may contain {@code *}
     * @return this configuration
     */
    public CorsConfiguration setAllowedHeaders(Iterable<String> headers) {
        replace(allowedHeaders, headers);
        return this;
    }

    /**
     * Returns the headers exposed to the browser.
     * @return an unmodifiable view of the headers
     */
    public Set<String> getExposedHeaders() {
        return Collections.unmodifiableSet(exposedHeaders);
    }

    /**
     * Replaces the headers exposed to the browser.
     * @param headers the headers
     * @return this configuration
     */
    public CorsConfiguration setExposedHeaders(String... headers) {
        return setExposedHeaders(Arrays.asList(headers));
    }

    /**
     * Replaces the headers exposed to the browser.
     * @param headers the headers
     * @return this configuration
     */
    public CorsConfiguration setExposedHeaders(Iterable<String> headers) {
        replace(exposedHeaders, headers);
        return this;
    }

    /**
     * Returns whether credentials are allowed.
     * @return the result
     */
    public boolean isAllowCredentials() {
        return allowCredentials;
    }

    /**
     * Enables or disables credentials.
     * @param allowCredentials the credentials flag
     * @return this configuration
     */
    public CorsConfiguration setAllowCredentials(boolean allowCredentials) {
        this.allowCredentials = allowCredentials;
        validate();
        return this;
    }

    /**
     * Returns the preflight cache duration in seconds.
     * @return the result
     */
    public long getMaxAge() {
        return maxAge;
    }

    /**
     * Sets the preflight cache duration in seconds.
     * @param maxAge the max age
     * @return this configuration
     */
    public CorsConfiguration setMaxAge(long maxAge) {
        this.maxAge = Math.max(0L, maxAge);
        return this;
    }

    /**
     * Returns the path patterns this configuration applies to.
     * @return an unmodifiable view of the patterns
     */
    public List<String> getPathPatterns() {
        return Collections.unmodifiableList(pathPatterns);
    }

    /**
     * Replaces the path patterns.
     * @param patterns the patterns, for example {@code /api/**}
     * @return this configuration
     */
    public CorsConfiguration setPathPatterns(String... patterns) {
        return setPathPatterns(Arrays.asList(patterns));
    }

    /**
     * Replaces the path patterns.
     * @param patterns the patterns, for example {@code /api/**}
     * @return this configuration
     */
    public CorsConfiguration setPathPatterns(Iterable<String> patterns) {
        pathPatterns.clear();
        if (patterns != null) {
            for (String pattern : patterns) {
                if (pattern != null && !pattern.trim().isEmpty()) {
                    pathPatterns.add(pattern.trim());
                }
            }
        }
        if (pathPatterns.isEmpty()) {
            pathPatterns.add("/**");
        }
        return this;
    }

    /**
     * Rejects configurations that combine credentials with wildcard origins. Echoing an
     * arbitrary {@code Origin} alongside {@code Access-Control-Allow-Credentials: true} allows
     * any site to read credentialed responses; credentials require an explicit origin allowlist.
     * @throws IllegalArgumentException when wildcard origins are combined with credentials
     */
    public void validate() {
        if (!allowCredentials) {
            return;
        }
        for (String origin : allowedOrigins) {
            if ("*".equals(origin) || origin.endsWith("/*")) {
                throw new IllegalArgumentException("CORS allow-credentials=true requires explicit"
                        + " allowed-origins; wildcard '" + origin + "' is not allowed. Configure"
                        + " allowed-origins before enabling credentials.");
            }
        }
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "CorsConfiguration{enabled=" + enabled + ", allowedOrigins=" + allowedOrigins
                + ", allowedMethods=" + allowedMethods + ", allowedHeaders=" + allowedHeaders
                + ", exposedHeaders=" + exposedHeaders + ", allowCredentials=" + allowCredentials
                + ", maxAge=" + maxAge + ", pathPatterns=" + pathPatterns + "}";
    }

    private static void replace(Set<String> target, Iterable<String> values) {
        target.clear();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.trim().isEmpty()) {
                    target.add(value.trim());
                }
            }
        }
        if (target.isEmpty()) {
            target.add("*");
        }
    }
}
