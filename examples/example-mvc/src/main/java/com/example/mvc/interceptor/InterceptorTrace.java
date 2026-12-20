package com.example.mvc.interceptor;

import org.tenonframework.web.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared request-scoped trace used by the demo interceptors to expose hook order.
 *
 * @author Tang
 */
final class InterceptorTrace {

    private static final String ATTRIBUTE = "interceptor.trace";

    private InterceptorTrace() {
    }

    /**
     * Appends a hook label to the current request trace.
     * @param context the current context
     * @param label the hook label
     */
    static void add(Context context, String label) {
        Object value = context.request().attribute(ATTRIBUTE);
        List<String> trace;
        if (value instanceof List) {
            @SuppressWarnings("unchecked")
            List<String> casted = (List<String>) value;
            trace = casted;
        } else {
            trace = new ArrayList<>();
            context.request().setAttribute(ATTRIBUTE, trace);
        }
        trace.add(label);
    }

    /**
     * Returns the current trace as a single comma-separated value.
     * @param context the current context
     * @return the trace text
     */
    static String text(Context context) {
        Object value = context.request().attribute(ATTRIBUTE);
        return value instanceof List ? value.toString() : "[]";
    }
}
