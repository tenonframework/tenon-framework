package com.example.mvc.interceptor;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.Context;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.Route;

/**
 * Timing interceptor that measures controller duration and stamps the response.
 *
 * @author Tang
 */
@Component
public class TimingInterceptor implements Interceptor {

    private static final Log LOG = LogFactory.getLog(TimingInterceptor.class);

    private static final String START = "timing.start";

    /** {@inheritDoc} */
    @Override
    public boolean beforeHandle(Context context, Route route) {
        InterceptorTrace.add(context, "timing.before");
        context.request().setAttribute(START, System.nanoTime());
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public void afterHandle(Context context, Route route, Object result) {
        InterceptorTrace.add(context, "timing.after");
        Object start = context.request().attribute(START);
        if (start instanceof Long) {
            long costMs = (System.nanoTime() - (Long) start) / 1_000_000L;
            context.response().header("X-Timing-Cost-Ms", String.valueOf(costMs));
        }
    }

    /** {@inheritDoc} */
    @Override
    public void finalProcess(Context context, Route route, Throwable error) {
        InterceptorTrace.add(context, "timing.final");
        context.response().header("X-Interceptor-Trace", InterceptorTrace.text(context));
        Object start = context.request().attribute(START);
        if (start instanceof Long) {
            LOG.info("Request " + route.getHttpMethod() + " " + route.getPath()
                    + " finished in " + ((System.nanoTime() - (Long) start) / 1_000_000L)
                    + " ms" + (error == null ? "" : " with error: " + error));
        }
    }

    /** {@inheritDoc} */
    @Override
    public int order() {
        return 10;
    }
}
