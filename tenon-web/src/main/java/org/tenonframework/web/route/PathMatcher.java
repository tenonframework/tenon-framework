package org.tenonframework.web.route;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Path matching rule used by {@link org.tenonframework.web.filter.RequestFilter} and
 * {@link org.tenonframework.web.intercept.Interceptor} to declare the URLs they apply to.
 *
 * <p>Build a matcher once and keep it in a field of the filter or interceptor so that the
 * pattern set is not rebuilt for every request:</p>
 *
 * <pre>{@code
 * private final PathMatcher pathMatcher = PathMatcher.build()
 *         .include("/api/**", "/admin/**")
 *         .exclude("/api/health", "/admin/login");
 *
 * @Override
 * public PathMatcher pathMatcher() {
 *     return pathMatcher;
 * }
 * }</pre>
 *
 * <p>Patterns use Ant-style syntax: {@code **} matches zero or more path segments,
 * {@code *} and {@code ?} match within a single segment, and a literal pattern matches
 * the whole path. Excludes always win over includes; when no include pattern is configured
 * every path matches (apart from excluded ones).</p>
 *
 * <p>Instances are configured through the fluent {@code include}/{@code exclude} methods,
 * which return {@code this}. Configuration must finish before the matcher is published
 * (typically as a final field); {@link #match(String)} is read-only and safe to call
 * concurrently from request threads.</p>
 *
 * @author Tang
 */
public final class PathMatcher {

    private final List<String> includes = new ArrayList<>();
    private final List<String> excludes = new ArrayList<>();
    /** Pre-split pattern segments so match() never calls String.split on patterns. */
    private final List<String[]> compiledIncludes = new ArrayList<>();
    private final List<String[]> compiledExcludes = new ArrayList<>();

    private PathMatcher() {
    }

    /**
     * Starts building a matcher. Call {@code include}/{@code exclude} on the returned instance
     * and store it as a field; there is no terminal {@code build()} step.
     * @return a new empty matcher
     */
    public static PathMatcher build() {
        return new PathMatcher();
    }

    /**
     * Adds include patterns supplied as an array or varargs.
     * @param patterns the Ant-style patterns
     * @return this matcher
     */
    public PathMatcher include(String... patterns) {
        return add(includes, patterns == null ? null : Arrays.asList(patterns));
    }

    /**
     * Adds include patterns supplied as a collection.
     * @param patterns the Ant-style patterns
     * @return this matcher
     */
    public PathMatcher include(Collection<String> patterns) {
        return add(includes, patterns);
    }

    /**
     * Adds exclude patterns supplied as an array or varargs.
     * @param patterns the Ant-style patterns
     * @return this matcher
     */
    public PathMatcher exclude(String... patterns) {
        return add(excludes, patterns == null ? null : Arrays.asList(patterns));
    }

    /**
     * Adds exclude patterns supplied as a collection.
     * @param patterns the Ant-style patterns
     * @return this matcher
     */
    public PathMatcher exclude(Collection<String> patterns) {
        return add(excludes, patterns);
    }

    /**
     * Returns whether the given request path is accepted by this rule.
     * @param path the request path, without the query string
     * @return {@code true} when the path is included and not excluded
     */
    public boolean match(String path) {
        String normalized = normalizePath(path);
        String[] pathSegments = segments(normalized);
        for (String[] pattern : compiledExcludes) {
            if (matchSegments(pattern, 0, pathSegments, 0)) {
                return false;
            }
        }
        if (compiledIncludes.isEmpty()) {
            return true;
        }
        for (String[] pattern : compiledIncludes) {
            if (matchSegments(pattern, 0, pathSegments, 0)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the configured include patterns, in declaration order.
     * @return an unmodifiable view of the include patterns
     */
    public List<String> getIncludes() {
        return Collections.unmodifiableList(includes);
    }

    /**
     * Returns the configured exclude patterns, in declaration order.
     * @return an unmodifiable view of the exclude patterns
     */
    public List<String> getExcludes() {
        return Collections.unmodifiableList(excludes);
    }

    /**
     * Matches a path against a single Ant-style pattern.
     *
     * <p>Supported syntax: {@code **} as a whole segment matches zero or more segments,
     * {@code *} and {@code ?} match within one segment, and {@code "/**"} or {@code "*"}
     * match every path.</p>
     *
     * @param pattern the Ant-style pattern
     * @param path the request path
     * @return {@code true} when the path matches the pattern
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
        return matchSegments(segments(pattern), 0, segments(path), 0);
    }

    private PathMatcher add(List<String> target, Collection<String> patterns) {
        List<String[]> compiled = target == includes ? compiledIncludes : compiledExcludes;
        if (patterns == null) {
            return this;
        }
        for (String raw : patterns) {
            String pattern = normalizePattern(raw);
            if (pattern != null && !target.contains(pattern)) {
                target.add(pattern);
                // "*" is a special wildcard matching every path, including multi-segment paths.
                compiled.add("*".equals(pattern) ? new String[]{"**"} : segments(pattern));
            }
        }
        return this;
    }

    private static String normalizePattern(String pattern) {
        if (pattern == null) {
            return null;
        }
        String normalized = pattern.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (!"*".equals(normalized) && !normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        return normalized;
    }

    private static String normalizePath(String path) {
        if (path == null) {
            return "/";
        }
        String normalized = path.trim();
        int query = normalized.indexOf('?');
        if (query >= 0) {
            normalized = normalized.substring(0, query);
        }
        if (normalized.isEmpty()) {
            return "/";
        }
        return normalized.startsWith("/") ? normalized : "/" + normalized;
    }

    private static String[] segments(String path) {
        List<String> parts = new ArrayList<>();
        for (String part : path.split("/")) {
            if (!part.isEmpty()) {
                parts.add(part);
            }
        }
        return parts.toArray(new String[0]);
    }

    private static boolean matchSegments(String[] pattern, int patternIndex,
                                         String[] path, int pathIndex) {
        while (patternIndex < pattern.length) {
            String current = pattern[patternIndex];
            if ("**".equals(current)) {
                if (patternIndex + 1 == pattern.length) {
                    return true; // Trailing ** also matches zero remaining segments.
                }
                for (int next = pathIndex; next <= path.length; next++) {
                    if (matchSegments(pattern, patternIndex + 1, path, next)) {
                        return true;
                    }
                }
                return false;
            }
            if (pathIndex == path.length || !segmentMatch(current, path[pathIndex])) {
                return false;
            }
            patternIndex++;
            pathIndex++;
        }
        return pathIndex == path.length;
    }

    private static boolean segmentMatch(String pattern, String segment) {
        int patternIndex = 0;
        int segmentIndex = 0;
        int starIndex = -1;
        int starMatch = 0;
        while (segmentIndex < segment.length()) {
            if (patternIndex < pattern.length()
                    && (pattern.charAt(patternIndex) == '?' || pattern.charAt(patternIndex) == segment.charAt(segmentIndex))) {
                patternIndex++;
                segmentIndex++;
            } else if (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') {
                starIndex = patternIndex++;
                starMatch = segmentIndex;
            } else if (starIndex >= 0) {
                patternIndex = starIndex + 1;
                segmentIndex = ++starMatch;
            } else {
                return false;
            }
        }
        while (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') {
            patternIndex++;
        }
        return patternIndex == pattern.length();
    }

    @Override
    public String toString() {
        return "PathMatcher{include=" + includes + ", exclude=" + excludes + '}';
    }
}
