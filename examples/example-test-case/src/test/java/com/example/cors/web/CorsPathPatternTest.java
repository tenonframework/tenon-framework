package com.example.cors.web;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.cors.CorsFilter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the Ant-style path pattern matcher used by the CORS filter.
 *
 * @author Tang
 */
class CorsPathPatternTest {

    @Test
    void globalPatternMatchesEverything() {
        assertTrue(CorsFilter.antMatch("/**", "/"));
        assertTrue(CorsFilter.antMatch("/**", "/api/users/1"));
    }

    @Test
    void prefixPatternMatchesBaseAndChildren() {
        assertTrue(CorsFilter.antMatch("/api/**", "/api"));
        assertTrue(CorsFilter.antMatch("/api/**", "/api/users"));
        assertTrue(CorsFilter.antMatch("/api/**", "/api/users/1"));
        assertFalse(CorsFilter.antMatch("/api/**", "/apix/users"));
        assertFalse(CorsFilter.antMatch("/api/**", "/other"));
    }

    @Test
    void singleSegmentPatternMatchesOnlyDirectChildren() {
        assertTrue(CorsFilter.antMatch("/api/*", "/api/users"));
        assertFalse(CorsFilter.antMatch("/api/*", "/api/users/1"));
        assertFalse(CorsFilter.antMatch("/api/*", "/api"));
    }

    @Test
    void exactPatternMatchesOnlySamePath() {
        assertTrue(CorsFilter.antMatch("/health", "/health"));
        assertFalse(CorsFilter.antMatch("/health", "/healthz"));
    }
}
