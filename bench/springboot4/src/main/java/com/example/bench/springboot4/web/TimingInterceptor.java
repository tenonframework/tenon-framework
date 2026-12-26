package com.example.bench.springboot4.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Equivalent of Tenon example-mvc's TimingInterceptor (order 10).
 *
 * @author Tang
 */
@Component
public class TimingInterceptor implements HandlerInterceptor {

    private static final String START = "timing.start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        InterceptorTrace.add(request, "timing.before");
        request.setAttribute(START, System.nanoTime());
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
                           Object handler, org.springframework.web.servlet.ModelAndView modelAndView) {
        InterceptorTrace.add(request, "timing.after");
        Object start = request.getAttribute(START);
        if (start instanceof Long) {
            long costMs = (System.nanoTime() - (Long) start) / 1_000_000L;
            response.setHeader("X-Timing-Cost-Ms", String.valueOf(costMs));
        }
        InterceptorTrace.add(request, "timing.final");
        response.setHeader("X-Interceptor-Trace", InterceptorTrace.text(request));
    }
}
