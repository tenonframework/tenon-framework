package org.tenonframework.web.staticres;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Static resource mapping settings.
 *
 * <p>An instance can be declared as a {@code @Bean} for programmatic configuration, or created
 * by {@link StaticConfigLoader} from the {@code web.static} section of {@code config.yml}.</p>
 *
 * <pre>
 * web:
 *   static:
 *     path-pattern: /**
 *     locations:
 *       - classpath:/static/**
 *       - file:./dist/**
 * </pre>
 *
 * <p>A location starts with {@code classpath:} or {@code file:}. The {@code /**} suffix denotes a
 * recursive directory root; the request path relative to {@code path-pattern} is appended to the
 * directory to locate the file. For {@code file:} locations, {@code ./} is resolved against the
 * directory that contains the running application jar.</p>
 *
 * @author Tang
 */
public final class StaticConfiguration {

    /** Default location used when none is configured. */
    public static final String DEFAULT_LOCATION = "classpath:/static/**";

    private boolean enabled = true;
    private String pathPattern = "/**";
    private final List<String> locations = new ArrayList<>(Collections.singletonList(DEFAULT_LOCATION));
    private long cacheSeconds = 0L;

    /**
     * Creates a configuration with conventional defaults.
     */
    public StaticConfiguration() {
    }

    /**
     * Returns whether static resource handling is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables static resource handling.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public StaticConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the path pattern under which static resources are served.
     * @return the path pattern
     */
    public String getPathPattern() {
        return pathPattern;
    }

    /**
     * Sets the path pattern under which static resources are served.
     * @param pathPattern the pattern, for example {@code /**}
     * @return this configuration
     */
    public StaticConfiguration setPathPattern(String pathPattern) {
        this.pathPattern = pathPattern == null || pathPattern.trim().isEmpty()
                ? "/**" : pathPattern.trim();
        return this;
    }

    /**
     * Returns the configured resource locations.
     * @return an unmodifiable view of the locations
     */
    public List<String> getLocations() {
        return Collections.unmodifiableList(locations);
    }

    /**
     * Replaces the resource locations.
     * @param locations the locations, for example {@code classpath:/static/**}
     * @return this configuration
     */
    public StaticConfiguration setLocations(String... locations) {
        return setLocations(Arrays.asList(locations));
    }

    /**
     * Replaces the resource locations.
     * @param locations the locations, for example {@code classpath:/static/**}
     * @return this configuration
     */
    public StaticConfiguration setLocations(Iterable<String> locations) {
        this.locations.clear();
        if (locations != null) {
            for (String location : locations) {
                if (location != null && !location.trim().isEmpty()) {
                    this.locations.add(location.trim());
                }
            }
        }
        if (this.locations.isEmpty()) {
            this.locations.add(DEFAULT_LOCATION);
        }
        return this;
    }

    /**
     * Returns the browser cache duration in seconds; zero disables the cache header.
     * @return the cache duration
     */
    public long getCacheSeconds() {
        return cacheSeconds;
    }

    /**
     * Sets the browser cache duration in seconds.
     * @param cacheSeconds the cache duration
     * @return this configuration
     */
    public StaticConfiguration setCacheSeconds(long cacheSeconds) {
        this.cacheSeconds = Math.max(0L, cacheSeconds);
        return this;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "StaticConfiguration{enabled=" + enabled + ", pathPattern=" + pathPattern
                + ", locations=" + locations + ", cacheSeconds=" + cacheSeconds + "}";
    }
}
