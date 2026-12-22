package com.example.web.pathrule;

import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.Context;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.PathMatcher;
import org.tenonframework.web.route.Route;

import java.util.List;

/**
 * Interceptor declaring its URLs through a matcher kept in a final field.
 *
 * @author Tang
 */
@Component
public class PathRuleInterceptor implements Interceptor {

    private final PathMatcher pathMatcher = PathMatcher.build()
            .include(List.of("/rule/api/**"))
            .exclude("/rule/api/**/internal/**");

    @Override
    public PathMatcher pathMatcher() {
        return pathMatcher;
    }

    @Override
    public boolean beforeHandle(Context context, Route route) {
        context.response().header("X-Rule-Interceptor", "applied");
        return true;
    }
}
