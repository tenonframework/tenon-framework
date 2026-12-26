package com.example.bench.springboot4.web;

import jakarta.servlet.http.HttpServletRequest;

import java.util.StringJoiner;

/**
 * Mirrors Tenon example-mvc's interceptor trace header.
 *
 * @author Tang
 */
final class InterceptorTrace {

    static final String KEY = "tenon.bench.interceptor.trace";

    private InterceptorTrace() {
    }

    static void add(HttpServletRequest request, String step) {
        @SuppressWarnings("unchecked")
        StringBuilder trace = (StringBuilder) request.getAttribute(KEY);
        if (trace == null) {
            trace = new StringBuilder();
            request.setAttribute(KEY, trace);
        }
        if (trace.length() > 0) {
            trace.append(", ");
        }
        trace.append(step);
    }

    static String text(HttpServletRequest request) {
        Object value = request.getAttribute(KEY);
        if (value == null) {
            return "";
        }
        return "[" + value + "]";
    }
}
