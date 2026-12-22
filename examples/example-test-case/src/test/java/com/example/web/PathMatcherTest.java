package com.example.web;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.PathMatcher;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the shared {@link PathMatcher} rule and its integration into the default
 * {@code matches} methods of {@link RequestFilter} and {@link Interceptor}.
 *
 * @author Tang
 */
class PathMatcherTest {

    @Test
    void buildChainsIncludeAndExcludeOverloads() {
        PathMatcher matcher = PathMatcher.build()
                .include("/api/**", "/admin/**")
                .include(Arrays.asList(" /api/** ", "", null, "public/**"))
                .exclude("/api/health")
                .exclude(List.of("/api/internal/**", "/api/health"));

        assertEquals(List.of("/api/**", "/admin/**", "/public/**"), matcher.getIncludes());
        assertEquals(List.of("/api/health", "/api/internal/**"), matcher.getExcludes());

        PathMatcher chain = PathMatcher.build();
        assertSame(chain, chain.include("/api/**"));
        assertSame(chain, chain.exclude("/api/health"));
    }

    @Test
    void emptyIncludesMatchEverythingExceptExcludes() {
        PathMatcher matcher = PathMatcher.build().exclude("/health", "/actuator/**");
        assertTrue(matcher.match("/api/users"));
        assertTrue(matcher.match("/"));
        assertFalse(matcher.match("/health"));
        assertFalse(matcher.match("/actuator/info"));
    }

    @Test
    void includesRestrictPathsAndExcludesWin() {
        PathMatcher matcher = PathMatcher.build()
                .include(List.of("/api/**", "/admin/**"))
                .exclude("/api/internal/**");
        assertTrue(matcher.match("/api/users/1"));
        assertTrue(matcher.match("/admin/settings"));
        assertFalse(matcher.match("/public/index"));
        assertFalse(matcher.match("/api/internal/metrics"));
    }

    @Test
    void antPatternSyntaxIsConsistent() {
        assertTrue(PathMatcher.antMatch("/**", "/"));
        assertTrue(PathMatcher.antMatch("/**", "/api/users/1"));
        assertTrue(PathMatcher.antMatch("*", "/anything"));
        assertTrue(PathMatcher.antMatch("/api/**", "/api"));
        assertTrue(PathMatcher.antMatch("/api/**", "/api/users/1"));
        assertFalse(PathMatcher.antMatch("/api/**", "/apix/users"));
        assertTrue(PathMatcher.antMatch("/api/*", "/api/users"));
        assertFalse(PathMatcher.antMatch("/api/*", "/api/users/1"));
        assertFalse(PathMatcher.antMatch("/api/*", "/api"));
        assertTrue(PathMatcher.antMatch("/api/us?rs", "/api/users"));
        assertTrue(PathMatcher.antMatch("/api/*.json", "/api/data.json"));
        assertFalse(PathMatcher.antMatch("/api/*.json", "/api/data.xml"));
        assertTrue(PathMatcher.antMatch("/api/**/detail", "/api/orders/1/detail"));
        assertFalse(PathMatcher.antMatch("/health", "/healthz"));
        assertFalse(PathMatcher.antMatch(null, "/api"));
        assertFalse(PathMatcher.antMatch("/api/**", null));
    }

    @Test
    void matcherNormalizesPatternsAndPaths() {
        PathMatcher matcher = PathMatcher.build().include("api/**").exclude("api/health");
        assertTrue(matcher.match("/api/users"));
        assertFalse(matcher.match("api/health"));
        assertFalse(matcher.match(null)); // null path is treated as the root, outside "/api/**"
        PathMatcher queryMatcher = PathMatcher.build().exclude("health");
        assertFalse(queryMatcher.match("/health?lang=en"));
        assertTrue(queryMatcher.match("/api/users?lang=en"));
    }

    @Test
    void filterMatchesDelegatesToCachedPathMatcher() {
        RuleFilter filter = new RuleFilter();
        assertSame(filter.fieldMatcher(), filter.pathMatcher());
        assertSame(filter.fieldMatcher(), filter.pathMatcher());

        assertTrue(filter.matches(request("/api/users/1")));
        assertFalse(filter.matches(request("/api/health")));
        assertFalse(filter.matches(request("/public/index")));
    }

    @Test
    void filterWithoutPathMatcherMatchesEveryRequest() {
        RequestFilter plain = context -> true;
        assertNull(plain.pathMatcher());
        assertTrue(plain.matches(request("/api/users")));
    }

    @Test
    void interceptorMatchesDelegatesToCachedPathMatcher() {
        RuleInterceptor interceptor = new RuleInterceptor();
        assertSame(interceptor.fieldMatcher(), interceptor.pathMatcher());
        assertSame(interceptor.fieldMatcher(), interceptor.pathMatcher());

        // The default matches() ignores the Route argument, so a null route is sufficient here.
        assertTrue(interceptor.matches(context("/api/orders/1"), null));
        assertFalse(interceptor.matches(context("/api/orders/internal/audit"), null));
        assertFalse(interceptor.matches(context("/public/index"), null));
    }

    @Test
    void interceptorWithoutPathMatcherMatchesEveryRequest() {
        Interceptor plain = new Interceptor() {
        };
        assertNull(plain.pathMatcher());
        assertTrue(plain.matches(context("/anything"), null));
    }

    private static Request request(String path) {
        Request request = mock(Request.class);
        when(request.path()).thenReturn(path);
        return request;
    }

    private static Context context(String path) {
        Context context = mock(Context.class);
        Request stub = request(path);
        when(context.request()).thenReturn(stub);
        return context;
    }

    /** Keeps the matcher in a final field so it is built only once. */
    private static final class RuleFilter implements RequestFilter {

        private final PathMatcher pathMatcher = PathMatcher.build()
                .include("/api/**")
                .exclude(List.of("/api/health"));

        PathMatcher fieldMatcher() {
            return pathMatcher;
        }

        @Override
        public PathMatcher pathMatcher() {
            return pathMatcher;
        }

        @Override
        public boolean filter(Context context) {
            return true;
        }
    }

    /** Keeps the matcher in a final field so it is built only once. */
    private static final class RuleInterceptor implements Interceptor {

        private final PathMatcher pathMatcher = PathMatcher.build()
                .include(Arrays.asList("/api/**"))
                .exclude("/api/**/internal/**");

        PathMatcher fieldMatcher() {
            return pathMatcher;
        }

        @Override
        public PathMatcher pathMatcher() {
            return pathMatcher;
        }
    }
}
