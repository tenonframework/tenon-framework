package com.example.web.pathrule;

import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.Context;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.route.PathMatcher;

import java.util.List;

/**
 * Filter declaring its URLs through a matcher kept in a final field.
 *
 * @author Tang
 */
@Component
public class PathRuleFilter implements RequestFilter {

    private final PathMatcher pathMatcher = PathMatcher.build()
            .include("/rule/api/**")
            .exclude(List.of("/rule/api/health"));

    @Override
    public PathMatcher pathMatcher() {
        return pathMatcher;
    }

    @Override
    public boolean filter(Context context) {
        context.response().header("X-Rule-Filter", "applied");
        return true;
    }

    @Override
    public int order() {
        return 10;
    }
}
