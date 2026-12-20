package com.example.mvc.interceptor;

import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.Context;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.Route;

import java.util.Collections;

/**
 * Demo auth interceptor that short-circuits requests to secure paths without a token.
 *
 * @author Tang
 */
@Component
public class AuthInterceptor implements Interceptor {

    /** {@inheritDoc} */
    @Override
    public boolean matches(Context context, Route route) {
        return route.getPath().startsWith("/users/secure");
    }

    /** {@inheritDoc} */
    @Override
    public boolean beforeHandle(Context context, Route route) {
        InterceptorTrace.add(context, "auth.before");
        String token = context.request().header("X-Auth-Token");
        if (token == null || token.isEmpty()) {
            context.response().status(401);
            context.response().body(Collections.singletonMap("error", "unauthorized"));
            return false;
        }
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public void afterHandle(Context context, Route route, Object result) {
        InterceptorTrace.add(context, "auth.after");
        context.response().header("X-Auth", "passed");
    }

    /** {@inheritDoc} */
    @Override
    public void finalProcess(Context context, Route route, Throwable error) {
        InterceptorTrace.add(context, "auth.final");
    }

    /** {@inheritDoc} */
    @Override
    public int order() {
        return 20;
    }
}
